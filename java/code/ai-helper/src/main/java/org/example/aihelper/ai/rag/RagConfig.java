package org.example.aihelper.ai.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentByParagraphSplitter;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/*
* Load RAG
* */

@Configuration
public class RagConfig {

	@Resource
	private EmbeddingModel qwenEmbeddingModel;
	@Resource
	private EmbeddingStore<TextSegment> embeddingStore;

	@Bean
	public ContentRetriever contentRetriever(){
		// ------- RAG -------
		// 1. Load documents
		List<Document> documents = FileSystemDocumentLoader.loadDocuments("src/main/resources/docs");
		// 2. Split documents (Max: 1000)
		DocumentByParagraphSplitter documentByParagraphSplitter =
				new DocumentByParagraphSplitter(1000, 200);
		// 3. Custom document loader and store in database
		EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
				.documentSplitter(documentByParagraphSplitter)      // Add Document Splitter
				.textSegmentTransformer(textSegment ->
					TextSegment.from(textSegment.metadata().getString("file_name")+
									"\n"+ textSegment.text()
							, textSegment.metadata()))
		// 4. Use Model
				.embeddingModel(qwenEmbeddingModel)
		// 5. Store
				.embeddingStore(embeddingStore)
				.build();

	// Load documents
		ingestor.ingest(documents);

	// Custom ingestor
		EmbeddingStoreContentRetriever contentRetriever = EmbeddingStoreContentRetriever.builder()
				.embeddingStore(embeddingStore)         // Set Store
				.embeddingModel(qwenEmbeddingModel)     // Set Model
				.maxResults(5)
				.minScore(0.75)         //Filter out results with scores less than 0.75, requires test and adjust.
				.build();

		return contentRetriever;
	}
}
