package br.com.project.tasks.core;

import org.springframework.data.annotation.Id;

import br.com.project.tasks.core.constant.TaskState;
import lombok.Data;

import java.time.LocalDate;

@Data
public class Task {
    @Id
    private String id;

    private String title;
    private String description;
    private Integer priority;
    private TaskState state;

    private Address address;

    // 08.12.2026
    private LocalDate createdAt;

    public Task(Builder builder) {
        this.id = builder.id;
        this.title = builder.title;
        this.description = builder.description;
        this.priority = builder.priority;
        this.state = builder.state;
        this.address = builder.address;
        this.createdAt = builder.createdAt;
    }

    public Task() {
    }

    public Task insert() {

        return builderFrom(this)
                .withTaskState(TaskState.INSERT)
                .withCreatedAt(LocalDate.now())
                .build();
    }

    public Task update(Task oldTask) {
        return builderFrom(this)
            // .withId(oldTask.getId())
            .withTaskState(oldTask.getState())
            .build();
    }

    public Task updateAddress(Address address){
        return builderFrom(this).withAddress(address).build();
    }

    public Task startTask(){
        return builderFrom(this).withTaskState(TaskState.DOING).build();
    }

    public Task done() { return builderFrom(this).withTaskState(TaskState.DONE).build(); }

    public boolean createdIsEmpty() {
        return this.createdAt == null;
    }

    public boolean isValidState() {
        return this.state != null;
    }

    public boolean isPriorityState() {
        return this.priority != null;
    }

    public Task createdAtNow(){
        return builderFrom(this)
                .withCreatedAt(LocalDate.now())
                .build();
    }

    public String getId(){
        return id;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private String title;
        private String description;
        private Integer priority;
        private TaskState state;
        private Address address;
        private LocalDate createdAt;

        public Builder(Task task) {
            this.id = task.id;
            this.title = task.title;
            this.description = task.description;
            this.priority = task.priority;
            this.state = task.state;
            this.address = task.address;
            this.createdAt = task.createdAt;
        }

        public Builder withId(String id) {
            this.id = id;
            return this;
        }

        public Builder() {
        }

        public Builder withTitle(String title) {
            this.title = title;
            return this;
        }

        public Builder withDescription(String description) {
            this.description = description;
            return this;
        }

        public Builder withPriority(Integer priority) {
            this.priority = priority;
            return this;
        }

        public Builder withTaskState(TaskState state) {
            this.state = state;
            return this;
        }

        public Builder withAddress(Address address) {
            this.address = address;
            return this;
        }

        public Builder withCreatedAt(LocalDate createdAt){
            this.createdAt = createdAt;
            return this;
        }

        public Task build() {
            return new Task(this);
        }
    }

    public static Builder builderFrom(Task task) {
        return new Builder(task);
    }
}
