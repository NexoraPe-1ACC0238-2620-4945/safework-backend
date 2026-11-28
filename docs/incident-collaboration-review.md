# Incident collaboration — draft backend contract

Base: the uploaded November 28 SafeWork source archive (including evidence, recovery and push workflows). This is a review implementation, not a verified build or deployable release. Apply only after comparing any newer local changes.

| Method | Path (after `/api/v1`) | Body | Result |
| --- | --- | --- | --- |
| GET | `/incidents/1/assignees?page=0` | none | 200 enabled, active same-company mobile members, 20 per page (employer only) |
| POST | `/assignments` | `{"incidentId":1,"assigneeId":2}` | 201 assignment; assignee optional for legacy employer self-assignment |
| POST | `/incidents/1/reassign` | `{"assigneeId":3}` | 200 incident |
| POST | `/incidents/1/start` | none | 200 incident |
| POST | `/incidents/1/resolution` | `{"text":"Resolution"}` | 200 incident |
| POST | `/incidents/1/return` | `{"reason":"Correction required"}` | 200 incident |
| POST | `/incidents/1/close` | none | 200 incident |
| POST | `/incidents/1/comments` | `{"text":"Comment"}` | 201 activity |
| GET | `/incidents/1/activity?page=0` | none | 200 list, latest first, up to 50 per page |

Incident responses add nullable `assigneeId`; `PENDING_REVIEW` is a new status. Reassigning resets an assigned/in-progress incident to `ASSIGNED`; pending reviews must be returned first. Closed incidents cannot be reassigned. Comments remain available to current participants (including on closed incidents); previous assignees who are not otherwise participants lose discussion access. Existing company-scoped incident visibility remains unchanged. An employer can self-assign and approve their own submission; no separate-reviewer rule was requested. Evidence editing is retained for reporter/current assignee. Legacy `CLOSED` incidents remain closed, and no fictional audit records are generated. Older clients must be updated before deploying this contract; direct closure from `IN_PROGRESS` is no longer valid.

Priority changes are now employer-only within the incident company (not restricted to the assigned employer); closed assignments cannot be reprioritized. The existing assignment list and detail endpoints remain scoped to the current assignee. Notifications are persisted in the same transaction as the workflow event, and push delivery uses the existing service. Recipients are active same-company participants or employers, deduplicated, excluding the action author. The notification message does not copy comment or resolution text.

Updated Android and Flutter clients implement the same status names, assignment directory, discussion/history, resolution submission, return and approval. The review action currently checks the server-side status under the incident write lock but does not include an expected resolution revision. A reviewer should refresh the incident before approval; a stale review across a return/resubmission cycle is a remaining concurrency hardening opportunity.

The full backend suite still needs to be run on an isolated MySQL instance using JDK 25 and the repository's existing verification scripts. HTTP regression coverage has been extended for disabled/foreign assignees, unrelated workers, review transitions, notification recipients and preservation of history. The migration test expects V8 in addition to the existing migrations. This implementation has not been compiled with the Spring Boot dependencies or run against MySQL in this environment.
