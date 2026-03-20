package co.edu.escuelaing.dockerspringdemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloRestController {

    private static final String template = "Hello, %s!";

    @GetMapping("/greeting")
    public String greeting(@RequestParam(value = "name", defaultValue = "World") String name) {
        return String.format(template, name);
    }

    @GetMapping("/greeting/concurrent")
    public String greetingConcurrent(@RequestParam(value = "name", defaultValue = "World") String name) {
        String threadName = Thread.currentThread().getName();
        return String.format("Hello, %s! Handled by thread: %s", name, threadName);
    }
}
