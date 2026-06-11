# Diagrams

PlantUML sources for database and design diagrams live here.

## Booking ERD

- Source: `booking-erd.puml`
- Scope: customer grooming appointments and their direct links to `users`, `pets`, and `service_catalog`

## Customer Booking Flow

- Dependency view: `booking-service/dependencies.puml`
- Activity overview: `booking-service/overview.puml`
- Scope: customer appointment creation first, with shop review and status updates as supporting operations

Open a `.puml` file with a PlantUML preview extension in the IDE, or render it from the project root:

```bash
plantuml docs/diagrams/booking-erd.puml
plantuml docs/diagrams/booking-service/dependencies.puml
plantuml docs/diagrams/booking-service/overview.puml
```

Those commands write rendered images next to the source files. Keep the `.puml` sources in Git so diagrams stay editable when the code changes.
