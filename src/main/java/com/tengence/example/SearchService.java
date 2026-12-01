package com.tengence.example;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch.core.CountRequest;
import co.elastic.clients.elasticsearch.core.CountResponse;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standard official Elasticsearch Java client code. It contains no Tengence
 * imports: switching to Tengence Search only changes the dependency and
 * configuration.
 */
@Service
public class SearchService {

    private static final String INDEX = "tengence";

    private final ElasticsearchClient client;

    public SearchService(ElasticsearchClient client) {
        this.client = client;
    }

    public Map<String, Object> search(String keyword) throws IOException {
        SearchRequest request = SearchRequest.of(search -> search
                .index(INDEX)
                .query(query -> query.match(match -> match
                        .field("title.tokens")
                        .query(FieldValue.of(keyword))))
                .from(0)
                .size(10));

        SearchResponse<JsonNode> response = client.search(request, JsonNode.class);

        List<JsonNode> hits = response.hits().hits().stream()
                .map(hit -> hit.source())
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", response.hits().total().value());
        result.put("relation", response.hits().total().relation().jsonValue());
        result.put("took", response.took());
        result.put("timed_out", response.timedOut());
        result.put("hits", hits);
        return result;
    }

    public Map<String, Object> count(String keyword) throws IOException {
        CountRequest request = CountRequest.of(count -> count
                .index(INDEX)
                .query(query -> query.match(match -> match
                        .field("title.tokens")
                        .query(FieldValue.of(keyword)))));

        CountResponse response = client.count(request);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", response.count());
        if (response.shards() != null) {
            result.put("_shards", Map.of(
                    "total", response.shards().total(),
                    "successful", response.shards().successful(),
                    "skipped", response.shards().skipped(),
                    "failed", response.shards().failed()));
        }
        return result;
    }
}
