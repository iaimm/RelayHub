
package com.example;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public class RelayHubTask {

    enum State {
        CREATED,
        QUEUED,
        RUNNING,
        RETRY_WAIT,
        SUCCEEDED,
        DEAD_LETTER
    }

    private static final Map<State, Set<State>> ALLOWED = Map.of(
            State.CREATED, EnumSet.of(State.QUEUED),
            State.QUEUED, EnumSet.of(State.RUNNING),
            State.RUNNING, EnumSet.of(
                    State.SUCCEEDED,
                    State.RETRY_WAIT,
                    State.DEAD_LETTER),
            State.RETRY_WAIT, EnumSet.of(State.QUEUED),
            State.SUCCEEDED, EnumSet.noneOf(State.class),
            State.DEAD_LETTER, EnumSet.noneOf(State.class)
    );

    private final String taskId;
    private final String idempotencyKey;
    private final String payload;
    private final String traceId;
    private State state;
    private long version;

    public RelayHubTask(
            String taskId,
            String idempotencyKey,
            String payload,
            String traceId) {
        this.taskId = taskId;
        this.idempotencyKey = idempotencyKey;
        this.payload = payload;
        this.traceId = traceId;
        this.state = State.CREATED;
        this.version = 0;
    }

    public void moveTo(State next) {
        if (!ALLOWED.get(state).contains(next)) {
            throw new IllegalStateException(
                    "非法状态迁移: " + state + " -> " + next);
        }
        state = next;
        version++;
    }

    public State state() {
        return state;
    }

    public long version() {
        return version;
    }

    public static void main(String[] args) {
        RelayHubTask task = new RelayHubTask(
                "task-demo-001",
                "idem-demo-001",
                "{\"action\":\"sync-demo\"}",
                "trace-demo-001");

        State[] path = {
                State.QUEUED,
                State.RUNNING,
                State.RETRY_WAIT,
                State.QUEUED,  // 模拟后续到期恢复，不是真实调度器
                State.RUNNING,
                State.SUCCEEDED
        };

        for (State next : path) {
            State previous = task.state();
            task.moveTo(next);
            System.out.println(
                    "OK " + previous + " -> " + next
                            + ", version=" + task.version());
        }

        try {
            task.moveTo(State.RUNNING);
        } catch (IllegalStateException exception) {
            System.out.println("REJECTED " + exception.getMessage());
        }

        System.out.println(
                "FINAL state=" + task.state()
                        + ", version=" + task.version());

        if (task.state() != State.SUCCEEDED || task.version() != 6) {
            throw new AssertionError("最终状态或版本不符合预期");
        }
    }
}