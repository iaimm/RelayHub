# RelayHub

## 1. 业务问题

RelayHub 面向需要把内部业务请求可靠地交给外部 API 的小型研发团队。

外部 API 可能超时、限流或返回 5xx。客户端盲目重试可能造成重复执行，进程故障可能造成任务丢失，缺少执行记录则难以追踪和恢复。

**核心问题：外部 API 不稳定时，如何保证任务不丢、尽量不重复、可追踪、可恢复？**

目标用户：需要统一提交、执行、重试和排查外部 API 任务的研发与运维人员。

## 2. 核心流程

```text
调用方
  │ 提交 idempotencyKey、payload、traceId
  ▼
任务接收 ── 重复请求 ──► 返回原任务，不新建任务
  │ 新请求
  ▼
保存任务：CREATED → QUEUED
  │
  ▼
异步执行器领取任务：QUEUED → RUNNING
  │
  ▼
调用外部 API
  ├─ 成功 ───────────────► SUCCEEDED
  ├─ 可重试失败 ─────────► RETRY_WAIT → QUEUED → RUNNING
  └─ 永久失败／重试耗尽 ─► DEAD_LETTER

每个阶段保存执行记录，并通过 traceId 串起排查线索。
DEAD_LETTER 的受控人工重放在后续实现，必须补权限、确认和审计。
```