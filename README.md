# Virtualization y Docker

Taller de virtualizacion y modularizacion usando Docker y AWS. Se construye una aplicacion web con Spring Boot, se empaqueta en contenedores Docker, se configura con docker-compose y se despliega en una instancia EC2 de AWS.

## Arquitectura

### Despliegue con Docker - Multiples contenedores

```mermaid
graph TD
    Client["Cliente (Browser)"]

    subgraph DockerHost["Docker Host"]
        C1["Container 1\nSpring Boot\nPuerto 34000:6000"]
        C2["Container 2\nSpring Boot\nPuerto 34001:6000"]
        C3["Container 3\nSpring Boot\nPuerto 34002:6000"]
    end

    Client -->|":34000/greeting"| C1
    Client -->|":34001/greeting"| C2
    Client -->|":34002/greeting"| C3
```

### Docker Compose

```mermaid
graph LR
    Client["Cliente (Browser)"]

    subgraph DockerCompose["Docker Compose"]
        Web["web\nSpring Boot\nPuerto 8087:6000"]
        DB["db\nMongoDB 5.0\nPuerto 27017"]
    end

    Client -->|":8087/greeting"| Web
    Web -.->|"conexion interna"| DB
```

### Diagrama de componentes

```mermaid
classDiagram
    class RestServiceApplication {
        +main(String[] args)
        -getPort() int
        -shutdownHook: Thread
    }
    class HelloRestController {
        -template: String
        +greeting(name: String) String
        +greetingConcurrent(name: String) String
    }
    class SpringBootApplication {
        <<framework>>
        +Tomcat embebido
        +Pool de hilos concurrentes
    }

    RestServiceApplication --> SpringBootApplication : inicia
    SpringBootApplication --> HelloRestController : registra
```

### Componentes principales

- **RestServiceApplication**: Clase principal que inicia Spring Boot con puerto configurable via variable de entorno `PORT` (default 5000). Incluye un shutdown hook para apagado elegante.
- **HelloRestController**: Controlador REST con dos endpoints:
  - `GET /greeting?name={name}` - Retorna un saludo. Default: "Hello, World!"
  - `GET /greeting/concurrent?name={name}` - Retorna un saludo con el nombre del hilo que maneja la solicitud, evidenciando el soporte de concurrencia.

### Concurrencia

Spring Boot usa Tomcat como servidor embebido, el cual maneja solicitudes concurrentes con un pool de hilos. El endpoint `/greeting/concurrent` muestra el nombre del hilo que procesa cada solicitud, demostrando que multiples solicitudes se atienden en paralelo.

### Apagado elegante

La aplicacion registra un `Runtime.getRuntime().addShutdownHook()` que cierra el contexto de Spring de manera ordenada al recibir una senal de terminacion (SIGTERM/SIGINT). Esto asegura que los recursos se liberen correctamente al detener el contenedor con `docker stop`.

## Prerrequisitos

- Java 17 o superior
- Maven 3.6+
- Docker instalado y corriendo
- Docker Compose

## Instalacion y ejecucion local

### 1. Clonar el repositorio

```bash
git clone https://github.com/<usuario>/Virtualization-y-Docker.git
cd Virtualization-y-Docker
```

### 2. Compilar el proyecto

```bash
mvn clean package
```

Esto genera el JAR en `target/` y copia las dependencias en `target/dependency/`.

Evidencia de compilacion:

```
[INFO] Compiling 2 source files with javac [debug target 17] to target/classes
[INFO] Building jar: .../target/dockerSpringDemo-1.0-SNAPSHOT.jar
[INFO] Copying spring-boot-starter-web-3.3.3.jar to .../target/dependency/spring-boot-starter-web-3.3.3.jar
[INFO] Copying spring-boot-3.3.3.jar to .../target/dependency/spring-boot-3.3.3.jar
[INFO] Copying tomcat-embed-core-10.1.28.jar to .../target/dependency/tomcat-embed-core-10.1.28.jar
...
[INFO] BUILD SUCCESS
```

### 3. Ejecutar localmente

```bash
PORT=6000 java -cp "target/classes:target/dependency/*" co.edu.escuelaing.dockerspringdemo.RestServiceApplication
```

Evidencia de ejecucion local:

```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v3.3.3)

Started RestServiceApplication in 0.663 seconds
```

Resultado al acceder a `http://localhost:6000/greeting`:

```
Hello, World!
```

Resultado al acceder a `http://localhost:6000/greeting?name=Docker`:

```
Hello, Docker!
```

### 4. Ejecutar tests

```bash
mvn test
```

## Ejecucion con Docker

### Construir la imagen

```bash
docker build --tag dockerspringprimer .
```

### Verificar la imagen

```bash
docker images
```

Evidencia desde Docker Desktop:

![Docker Images](images/docker-images.png)

Se pueden ver las imagenes relevantes del proyecto:
- `dockerspringprimer` (latest, 724.85 MB) - imagen construida desde el Dockerfile
- `virtualization-y-docker-web` (latest, 724.85 MB) - imagen generada por docker-compose
- `mongo` (5.0, 1.03 GB) - imagen de MongoDB para docker-compose
- `dsbaenar/firstsprkwebapprepo` (latest, 434.85 MB) - imagen taggeada para DockerHub

### Crear 3 instancias de contenedor

```bash
docker run -d -p 34000:6000 --name firstdockercontainer dockerspringprimer
docker run -d -p 34001:6000 --name firstdockercontainer2 dockerspringprimer
docker run -d -p 34002:6000 --name firstdockercontainer3 dockerspringprimer
```

### Verificar contenedores

```bash
docker ps
```

Evidencia:

```
NAMES                   IMAGE                PORTS                                           STATUS
firstdockercontainer3   dockerspringprimer   0.0.0.0:34002->6000/tcp, [::]:34002->6000/tcp   Up
firstdockercontainer2   dockerspringprimer   0.0.0.0:34001->6000/tcp, [::]:34001->6000/tcp   Up
firstdockercontainer    dockerspringprimer   0.0.0.0:34000->6000/tcp, [::]:34000->6000/tcp   Up
```

### Probar los contenedores

Evidencia de respuestas desde cada contenedor:

```bash
$ curl http://localhost:34000/greeting
Hello, World!

$ curl "http://localhost:34001/greeting?name=Docker"
Hello, Docker!

$ curl "http://localhost:34002/greeting/concurrent?name=Test"
Hello, Test! Handled by thread: http-nio-6000-exec-3
```

## Docker Compose

El archivo `docker-compose.yml` levanta la aplicacion web y una instancia de MongoDB.

```bash
docker-compose up -d
```

Verificar servicios:

```bash
docker ps
```

Evidencia de docker-compose ejecutandose:

```
NAMES   IMAGE                         PORTS                                           STATUS
db      mongo:5.0                     0.0.0.0:27017->27017/tcp, :::27017->27017/tcp   Up
web     virtualization-y-docker-web   0.0.0.0:8087->6000/tcp, [::]:8087->6000/tcp     Up
```

Evidencia del servicio web via docker-compose:

```bash
$ curl "http://localhost:8087/greeting?name=DockerCompose"
Hello, DockerCompose!
```

## Subir imagen a DockerHub

### Crear referencia con el nombre del repositorio

```bash
docker tag dockerspringprimer dsbaenar/firstsprkwebapprepo
```

### Verificar la referencia

```bash
docker images | grep -E "dockerspringprimer|dsbaenar/firstsprkwebapprepo"
```

Evidencia:

```
REPOSITORY                        TAG       IMAGE ID       SIZE
dsbaenar/firstsprkwebapprepo      latest    8fe4e6f263cb   725MB
dockerspringprimer                latest    8fe4e6f263cb   725MB
```

Ambas imagenes apuntan al mismo Image ID `8fe4e6f263cb`.

### Autenticarse y subir la imagen

```bash
docker login
docker push dsbaenar/firstsprkwebapprepo:latest
```

Evidencia del push:

```
The push refers to repository [docker.io/dsbaenar/firstsprkwebapprepo]
c991a0da1c34: Pushed
6226f78e6ebe: Pushed
86790fc5660d: Pushed
6ec3d3222f14: Pushed
ee6b40c8296a: Pushed
8a94dbfd2df3: Pushed
a1a1da678e13: Pushed
68093c37fcb2: Pushed
b1880b85613a: Pushed
latest: digest: sha256:8fe4e6f263cbda3d4bb45de16d0831f764fa1ee294904e28722fa8a15c6edd44 size: 856
```

La imagen queda disponible en DockerHub como `dsbaenar/firstsprkwebapprepo:latest`.

Evidencia del repositorio en DockerHub:

![DockerHub Repository](images/dockerhub-repo.png)

## Despliegue en AWS EC2

1. Crear una instancia EC2 (Amazon Linux 2 / Ubuntu)
2. Conectarse por SSH
3. Instalar Docker:

```bash
sudo yum update -y
sudo yum install -y docker
sudo service docker start
sudo usermod -aG docker ec2-user
```

4. Descargar y ejecutar la imagen:

```bash
docker pull <tu-usuario>/firstsprkwebapprepo:latest
docker run -d -p 8080:6000 <tu-usuario>/firstsprkwebapprepo:latest
```

5. Abrir el puerto 8080 en el Security Group de la instancia EC2
6. Acceder a: `http://<ip-publica-ec2>:8080/greeting`

## Evidencia de tests

Los tests automatizados verifican:

1. **greetingDefaultName** - `GET /greeting` retorna "Hello, World!"
2. **greetingWithName** - `GET /greeting?name=Docker` retorna "Hello, Docker!"
3. **greetingConcurrentEndpoint** - `GET /greeting/concurrent` responde con status 200
4. **concurrentRequestsAreHandled** - 10 solicitudes concurrentes con `ExecutorService` se procesan correctamente en paralelo

Evidencia de ejecucion de tests:

```
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running co.edu.escuelaing.dockerspringdemo.HelloRestControllerTest

  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v3.3.3)

Starting HelloRestControllerTest using Java 25.0.2
Started HelloRestControllerTest in 0.549 seconds

[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.123 s
[INFO]
[INFO] Results:
[INFO]
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] BUILD SUCCESS
```

## Estructura del proyecto

```
.
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── src
│   ├── main
│   │   └── java/co/edu/escuelaing/dockerspringdemo
│   │       ├── HelloRestController.java
│   │       └── RestServiceApplication.java
│   └── test
│       └── java/co/edu/escuelaing/dockerspringdemo
│           └── HelloRestControllerTest.java
└── README.md
```

## Tecnologias utilizadas

- Java 17
- Spring Boot 3.3.3
- Maven
- Docker / Docker Compose
- MongoDB 5.0
- AWS EC2

## Autor

Daniel Santiago Baenar
