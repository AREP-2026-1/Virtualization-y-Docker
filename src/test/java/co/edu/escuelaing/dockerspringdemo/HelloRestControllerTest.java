package co.edu.escuelaing.dockerspringdemo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@SpringBootTest
@AutoConfigureMockMvc
class HelloRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void greetingDefaultName() throws Exception {
        mockMvc.perform(get("/greeting"))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, World!"));
    }

    @Test
    void greetingWithName() throws Exception {
        mockMvc.perform(get("/greeting").param("name", "Docker"))
                .andExpect(status().isOk())
                .andExpect(content().string("Hello, Docker!"));
    }

    @Test
    void greetingConcurrentEndpoint() throws Exception {
        mockMvc.perform(get("/greeting/concurrent").param("name", "Test"))
                .andExpect(status().isOk());
    }

    @Test
    void concurrentRequestsAreHandled() throws Exception {
        int numRequests = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numRequests);
        List<Callable<String>> tasks = new ArrayList<>();

        for (int i = 0; i < numRequests; i++) {
            final int index = i;
            tasks.add(() -> mockMvc.perform(get("/greeting").param("name", "User" + index))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString());
        }

        List<Future<String>> results = executor.invokeAll(tasks);
        for (int i = 0; i < numRequests; i++) {
            assert results.get(i).get().equals("Hello, User" + i + "!");
        }
        executor.shutdown();
    }
}
