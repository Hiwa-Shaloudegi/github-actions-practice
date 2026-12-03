package dev.hiwa.taskapi.service;

import dev.hiwa.taskapi.entity.Task;
import dev.hiwa.taskapi.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskServiceTest {

    private TaskRepository repository;
    private TaskService service;

    @BeforeEach
    void setUp() {
        repository = mock(TaskRepository.class);
        service = new TaskService(repository);
    }

    @Test
    void shouldReturnAllTasks() {
        Task task1 = new Task();
        task1.setTitle("Learn Spring Boot");

        Task task2 = new Task();
        task2.setTitle("Learn GitHub Actions");

        List<Task> tasks = List.of(task1, task2);

        when(repository.findAll()).thenReturn(tasks);

        List<Task> result = service.findAll();

        assertEquals(2, result.size());
        assertEquals("Learn Spring Boot", result.get(0).getTitle());
        assertEquals("Learn GitHub Actions", result.get(1).getTitle());

        verify(repository).findAll();
    }

    @Test
    void shouldCreateTask() {
        Task savedTask = new Task();
        savedTask.setTitle("Learn Docker");

        when(repository.save(any(Task.class)))
                .thenReturn(savedTask);

        Task result = service.create("Learn Docker");

        assertEquals("Learn Docker", result.getTitle());
        assertFalse(result.isCompleted());

        verify(repository).save(any(Task.class));
    }
}