# Non-Functional Requirements

1. Build for failure.
2. Build for retries.
3. Build for downtimes.

## Additions

4. **AI degradation**: if the AI agent is slow or down, the app keeps working (manual steps, cached templates) and tells the user plainly.
5. **Safe retries**: retried requests must not create duplicates (idempotent create/update operations).
6. **Offline tolerance**: the UI should show the last known Today view and timeline when offline, and sync changes when the connection returns.
7. **Timeline performance**: the family timeline should load quickly for a typical family or friend group (target to be set, e.g. under 1 second for 10 members and 100 goals).
8. **Privacy and safety**: private goals never leak through the timeline or any API; child data is minimal; health and finance advice carries disclaimers.
9. **Observability**: log failures, retries and AI fallbacks so they can be diagnosed.
10. **Data durability**: the in-memory store is acceptable for the MVP only; data loss on restart is a known limitation until the relational DB is in place.
