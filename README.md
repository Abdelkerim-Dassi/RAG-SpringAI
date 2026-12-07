# RAG with Spring AI, Ollama and Weaviate

A retrieval-augmented generation (RAG) service in Java with **Spring Boot 3.5** and **Spring AI 1.0**. It ingests a PDF into a **Weaviate** vector store at startup and answers questions over it with a local LLM served by **Ollama**. Each answer comes back with the chunks it retrieved and their similarity scores, so you can see what grounded it.

Everything runs locally: no API keys, and no data leaves the machine.

## How it works

```
                 startup                                   request
PDF ──► PagePdfDocumentReader ──► TokenTextSplitter     GET /chat/{question}
                                        │                       │
                                        ▼                       ▼
                     bge-m3 embeddings (Ollama) ──► Weaviate ◄── similarity search
                                                                │
                                     QuestionAnswerAdvisor + chat memory
                                                                │
                                                                ▼
                                          deepseek-r1:1.5b (Ollama) ──► JSON answer
```

- **Ingestion** (`IngestionService`): runs once at startup. It reads the PDF page by page, splits it into token-sized chunks, then embeds and stores them in Weaviate.
- **Retrieval + generation** (`ChatController`): a Spring AI `ChatClient` with two advisors:
  - `QuestionAnswerAdvisor` injects the relevant chunks from the vector store into the prompt.
  - `MessageChatMemoryAdvisor` keeps a sliding window of the conversation, so follow-up questions work.
- **Transparency:** the response includes the top-2 retrieved chunks (id, metadata, score) next to the model's answer.

## Stack

| Layer | Choice |
|---|---|
| Framework | Spring Boot 3.5, Spring AI 1.0, Java 21 |
| LLM | `deepseek-r1:1.5b` via Ollama |
| Embeddings | `bge-m3` via Ollama (multilingual) |
| Vector store | Weaviate |
| Infra | Docker Compose (Ollama + Weaviate), started automatically by `spring-boot-docker-compose` |

## Run it

Requirements: Java 21 and Docker.

```bash
# 1. Start the app. Spring Boot brings up compose.yaml (Ollama + Weaviate) for you
./mvnw spring-boot:run

# 2. First run only: pull the models into the Ollama container
docker compose exec ollama ollama pull deepseek-r1:1.5b
docker compose exec ollama ollama pull bge-m3
```

Then ask a question:

```bash
curl "http://localhost:8080/chat/What%20is%20this%20article%20about"
```

```json
{
  "query": "What is this article about",
  "response": "...",
  "Retrieved_Chunks": [
    { "id": "...", "metadata": { "page_number": 1, "file_name": "..." }, "score": 0.83 },
    { "id": "...", "metadata": { "page_number": 3, "file_name": "..." }, "score": 0.79 }
  ]
}
```

## Use your own documents

Put a PDF in `src/main/resources/docs/` and point `IngestionService` at it:

```java
@Value("classpath:/docs/your-file.pdf")
private Resource pdf;
```

To swap models, change `spring.ai.ollama.chat.options.model` and `spring.ai.ollama.embedding.model` in `application.properties`.

## Project layout

```
src/main/java/com/abdelkerimdassi/rag_demo/
├── Application.java        # Spring Boot entry point
├── IngestionService.java   # PDF → chunks → embeddings → Weaviate (on startup)
└── ChatController.java     # GET /chat/{message}: RAG answer + retrieved chunks
compose.yaml                # Ollama + Weaviate
```
