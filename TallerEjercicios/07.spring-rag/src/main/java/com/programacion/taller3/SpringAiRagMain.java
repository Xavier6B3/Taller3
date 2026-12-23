package com.programacion.taller3;

import io.qdrant.client.PointIdFactory;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import io.qdrant.client.ValueFactory;
import io.qdrant.client.VectorsFactory;
import io.qdrant.client.grpc.Points;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.transformers.TransformersEmbeddingModel;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@SpringBootApplication
public class SpringAiRagMain {

    public static void main(String[] args) throws Exception {
        System.setProperty("PYTORCH_FLAVOR", "cpu");
        // SpringApplication.run(SpringAiRagMain.class, args);
        test();
    }

    public static void test() throws Exception {
        System.out.println("Spring Boot application started!");
        // You can add your logic here to interact with the RAG model or perform other tasks.

        // leer el PDF
        String pdfPath = "C:/Users/LENOVO/Downloads/2023-10-24-INSTRUCTIVO GENERAL DE TITULACIÓN DE GRADO-signed.pdf";
        try (InputStream pdfInputStream = new FileInputStream(pdfPath)) {
            Resource pdfResource = new InputStreamResource(pdfInputStream);

            // PagePdfDocumentReader reader = new PagePdfDocumentReader(pdfResource);
            TikaDocumentReader reader = new TikaDocumentReader(pdfResource);

            List<Document> documents = reader.get();

            System.out.println("Number of documents read: " + documents.size());

            // if(!documents.isEmpty()) {
            //     System.out.println("Documents content: ");
            //     System.out.println(documents.getFirst().getMetadata());
            //     System.out.println(documents.getFirst().getText());
            // }

            //-- Dividir los documentos en chunks de tamaño personalizado
            TokenTextSplitter splitter = TokenTextSplitter.builder()
                    .withChunkSize(300)
                    .build();

            List<Document> customChunks = splitter.apply(documents);

            System.out.println("Number of custom chunks: " + customChunks.size());

            // Mostrar el contenido del primer chunk
            // System.out.println();
            // var chunk0 = customChunks.get(0);
            //
            // System.out.println("Chunk 0 content: ");
            // chunk0.getMetadata()
            //         .forEach((key, value) -> System.out.println(key + ": " + value));
            // System.out.println(chunk0.getMetadata());
            // System.out.println(chunk0.getText());

            //--embeddings
            try (TransformersEmbeddingModel embeddingModel = new TransformersEmbeddingModel(MetadataMode.ALL)) {
                embeddingModel.setModelResource("classpath:models/model.onnx");
                embeddingModel.setTokenizerResource("classpath:models/tokenizer.json");
                embeddingModel.afterPropertiesSet();

                // var textos = List.of(
                //         chunk0.getText()
                // );
                var textos = customChunks.stream()
                        .map(Document::getText)
                        .toList();

                EmbeddingRequest request = new EmbeddingRequest(textos, null);

                EmbeddingResponse response = embeddingModel.call(request);

                System.out.println("Number of embeddings generated: " + response.getResults().size());

                //--base vectorial
                try (QdrantClient client = new QdrantClient(
                        QdrantGrpcClient.newBuilder("localhost", 6334, false).build())) {

                    int index = 1;
                    for (var it : response.getResults()) {
                        var vector = it.getOutput();
                        System.out.println("Embedding size: " + vector.length);

                        //insertar en la DB
                        var puntos = List.of(
                                Points.PointStruct.newBuilder()
                                        .setId(PointIdFactory.id(index))
                                        .setVectors(VectorsFactory.vectors(vector))
                                        .putAllPayload(Map.of(
                                                "text", ValueFactory.value(textos.get(index - 1))
                                        ))
                                        .build()
                        );
                        client.upsertAsync("test-rag", puntos).get();
                        index++;
                    }
                    System.out.println("Points inserted into Qdrant: " + (index - 1));
                }

                // Embedding embedding = response.getResults().getFirst();
                //
                //
                //     System.out.println(embedding.getMetadata());
                // System.out.println("dimension: " + embedding.getOutput().length);
                // System.out.println("embedding: " + Arrays.toString(embedding.getOutput()));
            }
        }
    }
}
