
package dev.hiwa.taskapi.controller;

import dev.hiwa.taskapi.entity.Task;
import dev.hiwa.taskapi.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService service;

    @Test
    void shouldReturnAllTasks() throws Exception {
        Task task = new Task();
        task.setTitle("Learn Spring Boot");

        when(service.findAll()).thenReturn(List.of(task));

        mockMvc.perform(get("/api/v1/tasks"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$[0].title").value("Learn Spring Boot"));

        verify(service).findAll();
    }

    @Test
    void shouldCreateTask() throws Exception {
        Task task = new Task();
        task.setTitle("Learn Docker");

        when(service.create("Learn Docker")).thenReturn(task);

        mockMvc.perform(post("/api/v1/tasks")
                                .contentType("application/json")
                                .content("""
                                {
                                    "title": "Learn Docker"
                                }
                                """))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.title").value("Learn Docker"));

        verify(service).create("Learn Docker");
    }

    @Test
    void shouldDeleteTask() throws Exception {
        mockMvc.perform(delete("/api/v1/tasks/1"))
               .andExpect(status().isOk());

        verify(service).delete(1L);
    }
}
