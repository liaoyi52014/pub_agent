package com.agent.pub.pubagent.service.vector;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.agent.pub.pubagent.model.VectorDocument;
import com.agent.pub.pubagent.model.VectorSearchResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ElasticsearchVectorService {

    private static final String FIELD_CONTENT = "content";
    private static final String FIELD_METADATA = "metadata";

    private final ElasticsearchClient client;
    private final String indexName;
    private final String vectorField;
    private final int vectorDims;
    private final AtomicBoolean indexReady = new AtomicBoolean(false);

    public ElasticsearchVectorService(
            ElasticsearchClient client,
            @Value("${app.elasticsearch.vector-index:vector_store}") String indexName,
            @Value("${app.elasticsearch.vector-field:embedding}") String vectorField,
            @Value("${app.elasticsearch.vector-dim:1024}") int vectorDims) {
        this.client = client;
        this.indexName = indexName;
        this.vectorField = vectorField;
        this.vectorDims = vectorDims;
    }

    public String store(VectorDocument document, float[] vector) {
        ensureIndex();
        Map<String, Object> source = buildSource(document, vector);
        try {
            IndexResponse response = client.index(request -> {
                request.index(indexName);
                if (document.id() != null && !document.id().isBlank()) {
                    request.id(document.id());
                }
                return request.document(source);
            });
            return response.id();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to index document into Elasticsearch", ex);
        }
    }

    public int bulkStore(List<VectorDocument> documents, List<float[]> vectors) {
        if (documents == null || documents.isEmpty()) {
            return 0;
        }
        if (vectors == null || vectors.size() != documents.size()) {
            throw new IllegalArgumentException("Vectors size must match documents size");
        }
        ensureIndex();
        BulkRequest.Builder bulk = new BulkRequest.Builder();
        for (int i = 0; i < documents.size(); i++) {
            VectorDocument document = documents.get(i);
            float[] vector = vectors.get(i);
            Map<String, Object> source = buildSource(document, vector);
            bulk.operations(op -> op.index(idx -> {
                idx.index(indexName);
                if (document.id() != null && !document.id().isBlank()) {
                    idx.id(document.id());
                }
                return idx.document(source);
            }));
        }
        try {
            BulkResponse response = client.bulk(bulk.build());
            int successCount = 0;
            if (response.items() != null) {
                for (var item : response.items()) {
                    if (item.error() == null) {
                        successCount++;
                    }
                }
            }
            return successCount;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to bulk index documents into Elasticsearch", ex);
        }
    }

    public List<VectorSearchResult> vectorSearch(float[] vector, int topK, int numCandidates) {
        ensureIndex();
        int resolvedTopK = topK <= 0 ? 4 : topK;
        int resolvedCandidates = numCandidates <= 0 ? Math.max(resolvedTopK * 5, resolvedTopK) : numCandidates;
        List<Float> queryVector = toVector(vector);
        try {
            SearchResponse<Map<String, Object>> response = client.<Map<String, Object>>search(request -> request
                            .index(indexName)
                            .knn(knn -> knn
                                    .field(vectorField)
                                    .queryVector(queryVector)
                                    .k(resolvedTopK)
                                    .numCandidates(resolvedCandidates)),
                    Map.class);
            return toResults(response);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to execute vector search", ex);
        }
    }

    public List<VectorSearchResult> matchSearch(String query, int size) {
        ensureIndex();
        int resolvedSize = size <= 0 ? 10 : size;
        try {
            SearchResponse<Map<String, Object>> response = client.<Map<String, Object>>search(request -> request
                            .index(indexName)
                            .size(resolvedSize)
                            .query(q -> q.match(m -> m.field(FIELD_CONTENT).query(query))),
                    Map.class);
            return toResults(response);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to execute match search", ex);
        }
    }

    private Map<String, Object> buildSource(VectorDocument document, float[] vector) {
        Map<String, Object> source = new HashMap<>();
        source.put(FIELD_CONTENT, document.content());
        source.put(FIELD_METADATA, document.metadata() == null ? Map.of() : document.metadata());
        source.put(vectorField, toVector(vector));
        return source;
    }

    private List<VectorSearchResult> toResults(SearchResponse<Map<String, Object>> response) {
        List<VectorSearchResult> results = new ArrayList<>();
        if (response.hits() == null || response.hits().hits() == null) {
            return results;
        }
        for (var hit : response.hits().hits()) {
            Map<String, Object> source = hit.source();
            if (source == null) {
                results.add(new VectorSearchResult(hit.id(), null, Map.of()));
                continue;
            }
            Object contentValue = source.get(FIELD_CONTENT);
            Object metadataValue = source.get(FIELD_METADATA);
            String content = contentValue == null ? null : contentValue.toString();
            Map<String, Object> metadata = metadataValue instanceof Map<?, ?>
                    ? (Map<String, Object>) metadataValue
                    : Map.of();
            results.add(new VectorSearchResult(hit.id(), content, metadata));
        }
        return results;
    }

    private List<Float> toVector(float[] vector) {
        if (vector == null) {
            return List.of();
        }
        List<Float> values = new ArrayList<>(vector.length);
        for (float value : vector) {
            values.add(value);
        }
        return values;
    }

    private void ensureIndex() {
        if (indexReady.get()) {
            return;
        }
        synchronized (this) {
            if (indexReady.get()) {
                return;
            }
            try {
                boolean exists = client.indices().exists(req -> req.index(indexName)).value();
                if (!exists) {
                    String mappingJson = """
                            {
                              "mappings": {
                                "properties": {
                                  "content": { "type": "text" },
                                  "metadata": { "type": "object" },
                                  "%s": {
                                    "type": "dense_vector",
                                    "dims": %d,
                                    "index": true,
                                    "similarity": "cosine"
                                  }
                                }
                              }
                            }
                            """.formatted(vectorField, vectorDims);
                    client.indices().create(req -> req
                            .index(indexName)
                            .withJson(new StringReader(mappingJson)));
                }
                indexReady.set(true);
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to ensure Elasticsearch index", ex);
            }
        }
    }
}
