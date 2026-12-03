package dev.hiwa.taskapi.service;

import dev.hiwa.taskapi.entity.Task;
import dev.hiwa.taskapi.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository repository;


    public List<Task> findAll() {
        return repository.findAll();
    }

    public Task findById(Long id) {
        return repository.findById(id)
                         .orElseThrow(() -> new RuntimeException("Task not found"));
    }

    public Task create(String title) {
        var task = new Task();
        task.setTitle(title);
        return repository.save(task);
    }

    public Task update(Long id, String title, boolean completed) {
        Task task = findById(id);
        task.setTitle(title);
        task.setCompleted(completed);
        return repository.save(task);
    }

    public void delete(Long id) {
        Task task = findById(id);
        repository.delete(task);
    }
}