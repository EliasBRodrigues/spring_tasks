package br.com.project.tasks.message;

import br.com.project.tasks.core.Task;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class TaskNotificationProducer {

    @Value("${kafka.test.notification.output}")
    private String topic;

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    public TaskNotificationProducer(KafkaTemplate<Object, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public Mono<Task> sendNotification(Task task) {
        return Mono.just(task)
                .map(it -> this.kafkaTemplate.send(topic, task)) // mapear task
                .map(it -> task)
                .doOnNext(it -> log.info("Task notification send success"));
    }
}
