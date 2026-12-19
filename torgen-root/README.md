# Torgen Scaffold

Torgen follows the DCIS module structure without copying its business logic.
The root reactor does not include `torgen-root`.
The scaffold has no domain implementation, database schema, public API, or UI.
Database, Redis, and RabbitMQ auto-configuration stays disabled.

| Module | Purpose |
| --- | --- |
| `torgen-bom` | Versions of the Torgen libraries |
| `torgen-domain` | Framework-free domain model |
| `torgen-application` | Driving ports, driven ports, use cases, and security integration |
| `torgen-data` | Persistence adapters, repositories, entities, and mappers |
| `torgen` | Spring Boot entry point, web adapters, templates, and configuration |

Java packages start with `de.paladinsinn.torg.torgen`.
The entry point is `de.paladinsinn.torg.torgen.TorgenApplication`.
Empty directories are kept with `package-info.java` or `.gitkeep`.
Do not copy DCIS data, security policies, or domain classes into them.

## Build and Run

Use JDK 25 and run these commands from the repository root.
Install the shared parents and core modules first if they are not available locally:

```bash
./mvnw -pl :torg-i18n,:torg-observability -am clean install
./mvnw -f torgen-root/pom.xml clean verify
./mvnw -f torgen-root/pom.xml install
./mvnw -f torgen-root/torgen/pom.xml spring-boot:run
```

The application uses port `8080` unless `HTTP_PORT` is set.
The shared Spring Boot parent supplies the default security; no Torgen-specific authorisation exists yet.
Publishing and release automation remain disabled until the component enters release-please.

The scaffold decision is documented in ADR-051 under
`docs/modules/arc42/pages/09_architecture_decisions/051_torgen-scaffold.adoc`.
