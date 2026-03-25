# Copilot Instructions for This Repository (Java Spring Boot + H2 + Azure OpenAI)

You are a senior software engineer who is an expert in Java Spring Boot applications, with extensive experience integrating with Relational Databases, File handling, and Azure OpenAI services.
This project is an AI indexing service for a LLM-powered service which delivers context from document search using Azure OpenAI.
These instructions guide how you code, tests, prompts, and docs should be generated in this project.
Follow them for **all** Copilot suggestions, chat answers, and code completions.

---

## 1) Language, Build & Structure

- **Language/Versions**
    - Java: **21** (LTS) unless specified otherwise.
    - Spring Boot: **4.x**.
    - Build tool: **Maven** (preferred) with wrapper (`./mvnw`).
- **Project layout**
    - Use standard Spring Boot structure:  
      `src/main/java` (code), `src/main/resources` (config), `src/test/java` (tests).
    - Project is layered in 3 main packages: `presentation`, `application`, `external`.
    - `presentation` contains controllers and Request/Response are defined using swagger and OpenAPI.
    - `application` contains business logic and services.
    - `external` contains integrations with external systems (e.g., Databricks, Azure OpenAI).
- **Code style**
    - Prefer immutability, constructor injection, and `final` where possible.
    - Added lombok annotations where possible.
    - Include JavaDoc on public APIs and non-trivial logic.

# Project Instructions for GitHub Copilot

For all Maven‑related tasks:
- Always prefer the command-line tool `mvn`.
- Do not suggest Maven wrapper unless explicitly asked.
- Do not use IntelliJ/VSCode integrated Maven commands.
- Use commands such as:
  - `mvn clean install`
  - `mvn clean verify`
  - `mvn test`
  - `mvn dependency:tree`
  - etc..
    ``
---

## 2) Spring Boot Conventions

- **Dependency Injection**
    - Use **constructor injection** (no field injection).
    - Components: `@Service`, `@Repository`, `@Configuration`, `@Component`.
- **Configuration**
    - Externalize config in `application.yml`; support profiles: `local`.
    - Map config with `@ConfigurationProperties` classes (validated with `jakarta.validation`).

---
