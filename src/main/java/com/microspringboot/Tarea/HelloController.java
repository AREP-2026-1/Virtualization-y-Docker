package com.microspringboot.Tarea;


@RestController
public class HelloController {

	@GetMapping("/")
	public static String index() {
		return "Greetings from MicroSpringBoot!";
	}

	@GetMapping("/pi")
	public static Double pi() {
		return Math.PI;
	}

	@GetMapping("/hello")
	public static String hello() {
		return "Hello Docker!";
	}

	@GetMapping("/greeting")
	public static String greeting(String name) {
		if (name == null || name.isEmpty()) {
			return "Hello, World!";
		}
		return "Hello, " + name + "!";
	}

	@GetMapping("/greeting/concurrent")
	public static String greetingConcurrent(String name) {
		String threadName = Thread.currentThread().getName();
		if (name == null || name.isEmpty()) {
			name = "World";
		}
		return "Hello, " + name + "! Handled by thread: " + threadName;
	}
}
