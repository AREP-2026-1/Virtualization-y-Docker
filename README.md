# Virtualization y Docker

Taller de virtualizacion y modularizacion usando Docker y AWS. Se construye una aplicacion web con el framework propio MicroSpringBoot (sin usar Spring), se empaqueta en contenedores Docker y se despliega en una instancia EC2 de AWS.

## Arquitectura

### Despliegue en AWS EC2 con Docker

```mermaid
graph TD
    Client["Cliente (Browser)"]

    subgraph AWS["AWS EC2 - Amazon Linux"]
        subgraph DockerEngine["Docker Engine"]
            Container["Container\nMicroSpringBoot\nPuerto 42000:6000"]
        end
    end

    Client -->|":42000/hello"| Container
```

### Diagrama de componentes - MicroSpringBoot Framework

```mermaid
classDiagram
    class Microspringboot {
        -controllerMethods: Map~String,Method~
        +main(String[] args)
        -HttpServer server
        -ExecutorService threadPool
        -ShutdownHook gracefulShutdown
    }
    class HelloController {
        +index() String
        +pi() Double
        +hello() String
        +greeting(name: String) String
        +greetingConcurrent(name: String) String
    }
    class RestController {
        <<annotation>>
    }
    class GetMapping {
        <<annotation>>
        +value() String
    }
    class HttpServer {
        <<java.net>>
        +create(InetSocketAddress, backlog)
        +setExecutor(Executor)
        +start()
        +stop(delay)
    }
    class ExecutorService {
        <<java.util.concurrent>>
        +newFixedThreadPool(10)
        +shutdown()
        +awaitTermination()
    }

    Microspringboot --> HttpServer : crea servidor HTTP
    Microspringboot --> ExecutorService : pool de hilos concurrentes
    Microspringboot --> HelloController : escanea via reflexion
    HelloController ..|> RestController : anotado con
    HelloController --> GetMapping : mapea endpoints
```

### Componentes principales

- **Microspringboot**: Clase principal del framework. Escanea clases anotadas con `@RestController` via reflexion, registra metodos anotados con `@GetMapping`, levanta un servidor HTTP con `com.sun.net.httpserver.HttpServer`, y despacha solicitudes al metodo correspondiente.
- **HelloController**: Controlador REST con cinco endpoints:
  - `GET /` - Retorna "Greetings from MicroSpringBoot!"
  - `GET /hello` - Retorna "Hello Docker!"
  - `GET /pi` - Retorna el valor de PI
  - `GET /greeting?name={name}` - Retorna un saludo personalizado
  - `GET /greeting/concurrent?name={name}` - Retorna un saludo con el nombre del hilo que maneja la solicitud
- **@RestController**: Anotacion para marcar una clase como controlador REST
- **@GetMapping**: Anotacion para mapear un metodo a una ruta HTTP GET

### Concurrencia

El framework usa un `ExecutorService` con un pool fijo de 10 hilos (`Executors.newFixedThreadPool(10)`) asignado al `HttpServer`. Cada solicitud HTTP es manejada por un hilo del pool, permitiendo atender multiples solicitudes en paralelo. El endpoint `/greeting/concurrent` muestra el nombre del hilo que procesa cada solicitud como evidencia.

### Apagado elegante

La aplicacion registra un `Runtime.getRuntime().addShutdownHook()` que:
1. Detiene el servidor HTTP con `server.stop(1)`
2. Invoca `threadPool.shutdown()` para dejar de aceptar nuevas tareas
3. Espera hasta 5 segundos con `awaitTermination()` para que los hilos activos terminen
4. Si no terminan, fuerza el cierre con `shutdownNow()`

Evidencia del apagado elegante al ejecutar `docker stop`:

```
Shutting down MicroSpringBoot gracefully...
MicroSpringBoot stopped.
```

## Prerrequisitos

- Java 17 o superior
- Maven 3.6+
- Docker instalado y corriendo

## Instalacion y ejecucion local

### 1. Clonar el repositorio

```bash
git clone https://github.com/dsbaenar/Virtualization-y-Docker.git
cd Virtualization-y-Docker
```

### 2. Compilar el proyecto

```bash
mvn clean package
```

### 3. Ejecutar localmente

```bash
PORT=6000 java -cp "target/classes:target/dependency/*" com.microspringboot.Tarea.Microspringboot
```

Evidencia de ejecucion local:

```
MicroSpringBoot starting...
Loading controller: com.microspringboot.Tarea.HelloController
  Mapped GET / -> index()
  Mapped GET /pi -> pi()
  Mapped GET /hello -> hello()
  Mapped GET /greeting -> greeting()
  Mapped GET /greeting/concurrent -> greetingConcurrent()
MicroSpringBoot started on port 6000
Endpoints available:
  http://localhost:6000/greeting
  http://localhost:6000/pi
  http://localhost:6000/greeting/concurrent
  http://localhost:6000/
  http://localhost:6000/hello
```

Evidencia de respuestas locales:

```bash
$ curl http://localhost:42000/hello
Hello Docker!

$ curl "http://localhost:42000/greeting?name=Docker"
Hello, Docker!

$ curl "http://localhost:42000/greeting/concurrent?name=Test"
Hello, Test! Handled by thread: pool-1-thread-5

$ curl http://localhost:42000/pi
3.141592653589793
```

## Ejecucion con Docker

### Construir la imagen

```bash
docker build --tag microspringboot .
```

### Ejecutar el contenedor

```bash
docker run -d -p 42000:6000 --name microspringboot microspringboot
```

### Verificar logs del contenedor

```bash
docker logs microspringboot
```

Evidencia:

```
MicroSpringBoot starting...
Loading controller: com.microspringboot.Tarea.HelloController
  Mapped GET / -> index()
  Mapped GET /pi -> pi()
  Mapped GET /hello -> hello()
  Mapped GET /greeting -> greeting()
  Mapped GET /greeting/concurrent -> greetingConcurrent()
MicroSpringBoot started on port 6000
Endpoints available:
  http://localhost:6000/greeting
  http://localhost:6000/pi
  http://localhost:6000/greeting/concurrent
  http://localhost:6000/
  http://localhost:6000/hello
```

## Subir imagen a DockerHub

### Taggear y subir

```bash
docker tag microspringboot dsbaenar/firstsprkwebapprepo:latest
docker push dsbaenar/firstsprkwebapprepo:latest
```

Evidencia del push:

```
The push refers to repository [docker.io/dsbaenar/firstsprkwebapprepo]
d4cc0f73d8a8: Pushed
f55fe9d7ab7c: Pushed
2b3dd495cc37: Pushed
...
latest: digest: sha256:9431f0c9888f4561ce37dd552bf46febf171203a83583bb15971a81a361bd990 size: 856
```

Evidencia de imagenes en Docker Desktop:

![Docker Images](images/docker-images.png)

Evidencia del repositorio en DockerHub:

![DockerHub Repository](images/dockerhub-repo.png)

## Despliegue en AWS EC2

### Conexion SSH a la instancia

```bash
ssh -i "Docker.pem" ec2-user@ec2-3-89-164-53.compute-1.amazonaws.com
```

Evidencia de conexion exitosa:

```
=== SSH Connection Successful ===
Host:  ip-172-31-24-71.ec2.internal
User:  ec2-user
Date:  Sat Mar 21 02:08:45 UTC 2026
OS:  NAME="Amazon Linux"
```

### Instalar Docker en la instancia

```bash
sudo yum update -y
sudo yum install -y docker
sudo service docker start
sudo usermod -a -G docker ec2-user
```

Evidencia de instalacion:

```
Installed:
  docker-25.0.14-1.amzn2023.0.2.x86_64
  containerd-2.2.1-1.amzn2023.0.1.x86_64
  runc-1.3.4-1.amzn2023.0.2.x86_64
  ...
Complete!
```

### Descargar y ejecutar la imagen

```bash
docker pull dsbaenar/firstsprkwebapprepo:latest
docker run -d -p 42000:6000 --name firstdockerimageaws dsbaenar/firstsprkwebapprepo
```

Evidencia del pull:

```
latest: Pulling from dsbaenar/firstsprkwebapprepo
817807f3c64e: Pull complete
0f154401b2e6: Pull complete
01efa0bb4ac6: Pull complete
...
Digest: sha256:9431f0c9888f4561ce37dd552bf46febf171203a83583bb15971a81a361bd990
Status: Downloaded newer image for dsbaenar/firstsprkwebapprepo:latest
```

### Verificar contenedor corriendo en EC2

```bash
docker ps
```

Evidencia:

```
CONTAINER ID   IMAGE                          PORTS                                         NAMES
c1b4decd558b   dsbaenar/firstsprkwebapprepo   0.0.0.0:42000->6000/tcp, :::42000->6000/tcp   firstdockerimageaws
```

### Verificar endpoints en EC2

```bash
$ curl http://localhost:42000/hello
Hello Docker!

$ curl "http://localhost:42000/greeting?name=Docker"
Hello, Docker!

$ curl "http://localhost:42000/greeting/concurrent?name=Test"
Hello, Test! Handled by thread: pool-1-thread-5

$ curl http://localhost:42000/pi
3.141592653589793
```

### Acceso publico

Abrir el puerto 42000 en el Security Group de la instancia EC2.

Evidencia de endpoints accesibles desde la URL publica de la instancia:

`http://ec2-3-89-164-53.compute-1.amazonaws.com:42000/hello`:

![EC2 Hello](images/ec2-hello.png)

`http://ec2-3-89-164-53.compute-1.amazonaws.com:42000/greeting?name=Docker`:

![EC2 Greeting](images/ec2-greeting.png)

`http://ec2-3-89-164-53.compute-1.amazonaws.com:42000/greeting/concurrent?name=Test`:

![EC2 Concurrent](images/ec2-concurrent.png)

## Estructura del proyecto

```
.
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── src
│   └── main
│       └── java/com/microspringboot/Tarea
│           ├── Microspringboot.java
│           ├── HelloController.java
│           ├── RestController.java
│           └── GetMapping.java
└── README.md
```

## Tecnologias utilizadas

- Java 17
- MicroSpringBoot (framework propio basado en reflexion)
- Maven
- Docker
- AWS EC2 (Amazon Linux)

## Autor

David Salomoón Baena Rubio

