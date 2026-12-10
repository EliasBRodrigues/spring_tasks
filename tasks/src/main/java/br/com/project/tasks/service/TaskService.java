package br.com.project.tasks.service;

import br.com.project.tasks.core.model.TaskDTO;
import br.com.project.tasks.message.TaskNotificationProducer;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import br.com.project.tasks.core.Address;
import br.com.project.tasks.core.Task;
import br.com.project.tasks.core.error.TaskNotFoundException;
import br.com.project.tasks.data.repository.TaskCustomRepository;
import br.com.project.tasks.data.repository.TaskRepository;
import br.com.project.tasks.data.web.TaskController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
public class TaskService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TaskController.class);

    private final TaskRepository taskRepository;
    private final TaskCustomRepository taskCustomRepository;
    private final AddressService addressService;
    private final TaskNotificationProducer taskNotificationProducer;

    public TaskService(TaskRepository taskRepository, TaskCustomRepository taskCustomRepository, AddressService addressService, TaskNotificationProducer taskNotificationProducer) {
        this.taskRepository = taskRepository;
        this.taskCustomRepository = taskCustomRepository;
        this.addressService = addressService;
        this.taskNotificationProducer = taskNotificationProducer;
    }

    public Mono<Page<Task>> findPaginated(Task task, Integer pageNumber, Integer pageSize) {
        return taskCustomRepository.findPaginated(task, pageNumber, pageSize);
    }

    // Mono: fluxo de dados que tem um item/ou nenhum
    public Mono<Task> insert(Task task) {
        return Mono.just(task)
                .map(Task::insert) // objetos simples
                .flatMap(it -> this.save(it))// ou this::save -> funcoes/lambda
                .doOnError(error -> LOGGER.info("error during save task, id: ", task.getTitle(), error));
    }

    // metodo de start na tarefa
    public Mono<Task> startTask(String id, String zipCode){
        return taskRepository.findById(id)
            .zipWhen(it -> addressService.getAddress(zipCode))
                .flatMap(it -> updateAddres(it.getT1(), it.getT2()))
                .map(Task::startTask)
                .flatMap(taskRepository::save)
                .flatMap(taskNotificationProducer::sendNotification)
                .switchIfEmpty(Mono.error(TaskNotFoundException::new))
                .doOnError(error -> LOGGER.error("error on start task, id {}", id, error))
                .retryWhen(Retry
                        .backoff(3, Duration.ofSeconds(1)) // entre cada tentativa tem um segundo de backoff
                        .maxBackoff(Duration.ofSeconds(10))
                        .jitter(0.5) // diminuir possibilidade de concorrencia
                        .filter(throwable -> throwable instanceof TaskNotFoundException));
    }

    // metodo para atualizar endereco da tarefa
    private Mono<Task> updateAddres(Task task, Address address){
        return Mono.just(task).map(it -> task.updateAddress(address));
    }

    private Mono<Task> save(Task task) {
        return Mono.just(task).doOnNext(t -> LOGGER.info("saving task with title", task.getTitle()))
                .flatMap(taskRepository::save); // enviar atributo reativo
    }

    public Mono<Task> update(Task task) {
        return taskRepository.findById(task.getId())
            .map(task::update)
            .flatMap(taskRepository::save)
            .switchIfEmpty(Mono.error(TaskNotFoundException::new))
            .doOnError(e -> LOGGER.error("Error during update task id {}", task.getId(), e.getMessage()));
    }

    public Mono<Void> deleteById(String id) {
       return taskRepository.deleteById(id);
    }

    public Mono<Task> done(Task task) {
        return Mono.just(task)
                .doOnNext(it -> log.info("Finishing task. ID: {}", task.getId()))
                .map(Task::done)
                .flatMap(taskRepository::save);
    }

    public Flux<Task> refreshCreatedAt() {
        return taskRepository.findAll()
                .filter(Task::createdIsEmpty)
                .map(Task::createdAtNow)
                .flatMap(taskRepository::save);
    }

    public Mono<List<Task>> doneMany(List<String> ids) {
        return Flux.fromIterable(ids)
                .flatMap(id -> taskRepository.findById(id).map(Task::done)
                        .flatMap(taskRepository::save)
                        .doOnNext(it -> log.info("Done task ID {}", it.getId())))
                .collectList();
    }

    // finalizar tarefas antigas automaticamente
    @PostConstruct // inicializar instancia
    private void schedulerDoneOlderTasks() {
        Mono.delay(Duration.ofSeconds(5))
                .doOnNext(it -> log.info("Starting task monitoring"))
                .subscribe(); // funcao executada apos 5 segundos

        Flux.interval(Duration.ofSeconds(10)) // cenario real usaria ofDays
                .flatMap(it -> doneOlderTasks())
                .filter(tasks -> tasks > 0)
                .doOnNext(tasks -> log.info("{} task(s) completed after being active for over 7 days", tasks))
                .subscribe(); // sem return, registrar funcionalidade no fluxo
    }

    private Mono<Long> doneOlderTasks() {
        // pegar tarefas com menos de uma semana
        return taskCustomRepository.updateStateToDoneForOlderTasks(LocalDate.now().minusDays(7));
    }

}
