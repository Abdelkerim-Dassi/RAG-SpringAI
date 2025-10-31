package com.abdelkerimdassi.rag_demo;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.ai.vectorstore.SearchRequest;


import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ChatController {

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    ChatMemory chatMemory = MessageWindowChatMemory.builder().build();


    public ChatController(ChatClient.Builder builder, VectorStore vectorStore){
        this.chatClient = builder
                .defaultAdvisors(new QuestionAnswerAdvisor(vectorStore),MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        this.vectorStore = vectorStore; // reuse same vector store from ingestion
    }


    
    /*@GetMapping("/chat/{message}")
    public String chat(@PathVariable String message) {
        return chatClient.prompt()
                .user(message)
                .call()
                .content();
    }*/

    @GetMapping("/chat/{message}")
    public Map<String, Object> chat(@PathVariable String message){

        // Retrieve topK documents
        List<Document> retrievedDocs = vectorStore.similaritySearch(
        SearchRequest.builder()
                .query(message)  //  user query
                .topK(2)         // limit to 2 most relevant chunks
                .build() );

        // Only return metadata
        List<Map<String, Object>> retrievedMetadata = retrievedDocs.stream()
        .map(doc -> Map.of(
            "id", doc.getId(),
            "metadata",  doc.getMetadata(),
             "score", doc.getScore()
             ))
             .toList();


        // Call the LLM using the full chat client 
        String llmResponse = chatClient.prompt()
                .user(message)
                .call()
                .content();

        // Return response + retrieved metadata
        Map<String, Object> result = new HashMap<>();
        result.put("query", message);
        result.put("response", llmResponse);
        result.put("Retrieved_Chunks", retrievedMetadata);

        return result;
    }
}
