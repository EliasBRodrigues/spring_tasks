package br.com.project.tasks.message;

import br.com.project.tasks.core.Task;
import br.com.project.tasks.service.TaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class TaskNotificationConsumer {

    @Autowired
    private TaskService taskService;

    // nao chama em nenhum momento no codigo, metodo de monitoramento
    @KafkaListener(
            topics = "${kafka.test.notification.output}",
            groupId = "${kafka.test.notification.group.id}")
    public void receiveTaskNotification(Task task) {
        Mono.just(task)
                .doOnNext(it -> log.info("Receveing task to finish. ID {}", task.getId()))
                .flatMap(taskService::done)
                .block();

                // alterando status de uma tarefa pode utilizar o subscribe() - iniciando o fluxo sem bloqueio
                // delayElement(Duration.ofSeconds(10) - simula Thread
                //.subscribe() - multiplas tarefas sendo atualizadas

    }

}
