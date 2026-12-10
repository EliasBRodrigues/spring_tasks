package br.com.project.tasks.data.repository;

import br.com.project.tasks.core.constant.TaskState;
import com.mongodb.client.result.UpdateResult;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.ReactiveMongoOperations;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

import br.com.project.tasks.core.Task;
import reactor.core.publisher.Mono;

import java.time.LocalDate;
import java.util.List;

@Repository
public class TaskCustomRepository {

    private final ReactiveMongoOperations mongoOperations;
    private final ReactiveMongoTemplate reactiveMongoTemplate;

    public TaskCustomRepository(ReactiveMongoOperations mongoOperations, ReactiveMongoTemplate reactiveMongoTemplate) {
        this.mongoOperations = mongoOperations;
        this.reactiveMongoTemplate = reactiveMongoTemplate;
    }

    public Mono<Page<Task>> findPaginated(Task task, Integer page, Integer size) {
        return queryExample(task)
                .zipWith(pageableMono(page,size))
                .flatMap(it -> execute(task, it.getT1(), it.getT2()));
    }

    private Mono<Page<Task>> execute(Task task, Example<Task> example, Pageable pageable) {
        return query(example, pageable, task)
                .flatMap(query -> mongoOperations.find(query, Task.class).collectList())
                .flatMap(tasks -> paginate(tasks, pageable,example));
    }

    private Mono<Page<Task>> paginate(List<Task> tasks, Pageable pageable, Example<Task> example){
        return Mono.just(tasks)
                .flatMap(it -> mongoOperations.count(Query.query(Criteria.byExample(example)), Task.class))
                .map(counter -> PageableExecutionUtils.getPage(tasks, pageable, () -> counter));
    }

    private Mono<Pageable> pageableMono(int page, int size){
        return Mono.just(PageRequest.of(page, size, Sort.by("title").ascending()));
    }

    private Mono<Example<Task>> queryExample(Task task) {
        return Mono.just(task)
                .map(it -> ExampleMatcher.matching().withIgnorePaths("priority", "state"))
                .map(matcher -> Example.of(task, matcher));
    }

    private Mono<Query> query(Example<Task> example, Pageable pageable, Task task) {
        return Mono.just(task)
                .map(ex ->  Query.query(Criteria.byExample(example)).with(pageable))
                .flatMap(query -> validatePriority(query, task))
                .flatMap(query -> validateState(query, task));
    }

    // transformar codigo em reativo -> transformar em fluxo
    public Mono<Query> validateState(Query query, Task task) {
        return Mono.just(task)
//                .filter(it -> task.getState != null)
                .filter(Task::isValidState)
                .map(it -> query.addCriteria(Criteria.where("state").is(task.getState())))
                .defaultIfEmpty(query);
    }

    public Mono<Query> validatePriority(Query query, Task task) {
        return Mono.just(task)
//                .filter(it -> task.getPriority() > 0)
                .filter(Task::isPriorityState)
                .map(it -> query.addCriteria(Criteria.where("priority").is(task.getPriority())))
                .defaultIfEmpty(query);
    }
    //

    public Mono<Long> updateStateToDoneForOlderTasks(LocalDate date) {
        return reactiveMongoTemplate.updateMulti(
                Query.query(Criteria.where("created").lte(date).and("state").is(TaskState.DOING)), // less than equals - lte
                Update.update("state", TaskState.DONE),
                Task.class
        ).map(UpdateResult::getMatchedCount);
    }

    //    public Mono<Page<Task>> findPaginated(Task task, Integer page, Integer size) {
//        Pageable pageable = PageRequest.of(page, size, Sort.by("title").ascending());
//
//        ExampleMatcher matcher = ExampleMatcher.matching().withIgnorePaths("priority", "state");
//        Example<Task> example = Example.of(task, matcher);
//
//        Query query = Query.query(Criteria.byExample(example)).with(pageable);
//
//        if (task.getPriority() > 0) {
//            query.addCriteria(Criteria.where("priority").is(task.getPriority()));
//        }
//
//        if (task.getState() != null) {
//            query.addCriteria(Criteria.where("state").is(task.getState()));
//        }
//
//        // return PageableExecutionUtils.getPage(mongoOperations.find(query, Task.class), pageable, () ->
//        //         mongoOperations.count(query, Task.class));
//
//        return mongoOperations.find(query, Task.class)
//            .collectList()
//            .zipWith(mongoOperations.count(Query.query(Criteria.byExample(example)), Task.class))
//            .map(tuple -> PageableExecutionUtils.getPage(tuple.getT1(), pageable, tuple::getT2));
//
//    }

}
