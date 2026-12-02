package com.tengence.example.document;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.CountRequest;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tengence.elasticsearch.autoconfigure.ElasticsearchProperties;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Document search examples built with the official Elasticsearch Java client.
 */
@Service
public class DocumentSearchService {

    private final ElasticsearchClient client;
    private final ObjectMapper objectMapper;

    public DocumentSearchService(ElasticsearchClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    public DocumentSearchResult search(DocumentSearchRequest request) throws IOException {
        List<Query> filters = new ArrayList<>();
        if (request.documentIds() != null && !request.documentIds().isEmpty()) {
            filters.add(Query.of(q -> q.terms(t -> t
                    .field("item_id")
                    .terms(v -> v.value(request.documentIds().stream()
                            .map(FieldValue::of)
                            .toList())))));
        }
        if (request.minIdLength() != null) {
            JsonData minIdLength = JsonData.of(request.minIdLength());
            Query minIdLengthQuery = Query.of(q -> q.script(sc -> sc
                    .script(si -> si
                            .source("doc['item_id'].value.length() >= params.min")
                            .params("min", minIdLength))));
            filters.add(minIdLengthQuery);
        }

        Query query = Query.of(q -> {
            q.bool(b -> {
                b.must(m -> m.multiMatch(mm -> mm
                        .fields("title.tokens^2", "description.tokens")
                        .query(request.keyword())));
                if (!filters.isEmpty()) {
                    b.filter(filters);
                }
                if (request.excludeDocumentId() != null) {
                    b.mustNot(mn -> mn.term(t -> t
                            .field("item_id")
                            .value(request.excludeDocumentId())));
                }
                return b;
            });
            return q;
        });

        SearchRequest.Builder builder = new SearchRequest.Builder()
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(query)
                .from(request.page() * request.size())
                .size(request.size());

        if (request.sortField() != null) {
            builder.sort(sortOptions(request.sortField(), request.sortOrder()));
            if (request.secondSortField() != null) {
                builder.sort(sortOptions(request.secondSortField(), request.secondSortOrder()));
            }
        }
        if (request.highlight()) {
            builder.highlight(h -> h.fields("title.tokens", f -> f));
        }
        if (request.facets()) {
            builder.aggregations("by_item", a -> a.terms(t -> t.field("item_id").size(10)));
            builder.aggregations("item_length", a -> a.stats(s -> s.script(si -> si
                    .source("doc['item_id'].value.length()"))));
        }
        if (request.trackTotalHits() != null) {
            builder.trackTotalHits(t -> t.enabled(request.trackTotalHits()));
        }

        return toResult(client.search(builder.build(), JsonNode.class));
    }

    public DocumentSearchResult all() throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .size(10)));
    }

    public DocumentSearchResult match(String keyword) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.match(m -> m
                        .field("title.tokens")
                        .query(FieldValue.of(keyword))))
                .size(10)));
    }

    public DocumentSearchResult phrase(String phrase) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchPhrase(m -> m
                        .field("title.tokens")
                        .query(phrase)))
                .size(10)));
    }

    public DocumentSearchResult phrasePrefix(String phrase) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchPhrasePrefix(m -> m
                        .field("title.tokens")
                        .query(phrase)))
                .size(10)));
    }

    public DocumentSearchResult autocomplete(String prefix) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.prefix(p -> p
                        .field("title.value")
                        .value(prefix)))
                .size(10)));
    }

    public DocumentSearchResult typo(String keyword) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.fuzzy(f -> f
                        .field("title.tokens")
                        .value(FieldValue.of(keyword))
                        .fuzziness("1")))
                .size(10)));
    }

    public DocumentSearchResult lookupIds(List<String> ids) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.ids(i -> i.values(ids)))
                .size(10)));
    }

    public DocumentSearchResult lookupTerms(List<String> ids) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.terms(t -> t
                        .field("item_id")
                        .terms(v -> v.value(ids.stream().map(FieldValue::of).toList()))))
                .size(10)));
    }

    public DocumentSearchResult range(String min, String max) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.range(r -> r.untyped(u -> {
                    u.field("item_id");
                    if (min != null) {
                        u.gte(JsonData.of(min));
                    }
                    if (max != null) {
                        u.lte(JsonData.of(max));
                    }
                    return u;
                })))
                .size(10)));
    }

    public DocumentSearchResult withTitle() throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.exists(e -> e.field("title.value")))
                .size(10)));
    }

    public DocumentSearchResult wildcard(String pattern) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.wildcard(w -> w
                        .field("title.value")
                        .value(pattern)))
                .size(10)));
    }

    public DocumentSearchResult regexp(String pattern) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.regexp(r -> r
                        .field("title.value")
                        .value(pattern)))
                .size(10)));
    }

    public DocumentSearchResult queryString(String queryText) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.queryString(qs -> qs
                        .query(queryText)
                        .fields("title.tokens", "description.tokens")))
                .size(10)));
    }

    public DocumentSearchResult simpleQuery(String queryText) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.simpleQueryString(qs -> qs
                        .query(queryText)
                        .fields("title.tokens", "description.tokens")))
                .size(10)));
    }

    public DocumentSearchResult filter(String documentId, Integer minIdLength) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.bool(b -> {
                    b.filter(f -> f.term(t -> t.field("item_id").value(documentId)));
                    if (minIdLength != null) {
                        b.filter(f -> f.script(sc -> sc.script(si -> si
                                .source("doc['item_id'].value.length() >= params.min")
                                .params("min", JsonData.of(minIdLength)))));
                    }
                    return b;
                }))
                .size(10)));
    }

    public DocumentSearchResult should(List<String> ids) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.bool(b -> b
                        .should(ids.stream()
                                .map(id -> Query.of(qq -> qq.term(t -> t.field("item_id").value(id))))
                                .toList())
                        .minimumShouldMatch("1")
                        .filter(f -> f.matchAll(m -> m))))
                .size(10)));
    }

    public DocumentSearchResult strict(String documentId) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.constantScore(cs -> cs
                        .filter(f -> f.term(t -> t.field("item_id").value(documentId)))))
                .size(10)));
    }

    public DocumentSearchResult similar(String keyword) throws IOException {
        Query title = Query.of(q -> q.match(m -> m
                .field("title.tokens")
                .query(FieldValue.of(keyword))));
        Query description = Query.of(q -> q.match(m -> m
                .field("description.tokens")
                .query(FieldValue.of(keyword))));
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.disMax(d -> d.queries(List.of(title, description))))
                .size(10)));
    }

    public DocumentSearchResult boost(String downrankId) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.boosting(b -> b
                        .positive(p -> p.matchAll(m -> m))
                        .negative(n -> n.term(t -> t
                                .field("item_id")
                                .value(downrankId)))
                        .negativeBoost(0.1)))
                .size(10)));
    }

    public DocumentSearchResult recommend(String keyword) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.functionScore(fs -> fs
                        .query(inner -> inner.match(m -> m
                                .field("title.tokens")
                                .query(FieldValue.of(keyword))))
                        .functions(fn -> fn.randomScore(rs -> rs))
                        .boostMode(co.elastic.clients.elasticsearch._types.query_dsl.FunctionBoostMode.Multiply)))
                .size(10)));
    }

    public DocumentSearchResult scriptFilter(Integer minIdLength) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.script(sc -> sc
                        .script(si -> si
                                .source("doc['item_id'].value.length() >= params.min")
                                .params("min", JsonData.of(minIdLength)))))
                .size(10)));
    }

    public DocumentSearchResult page(int page, int size) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .from(page * size)
                .size(size)));
    }

    public DocumentSearchResult empty() throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .size(0)));
    }

    public DocumentSearchResult total(boolean exact) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .size(3)
                .trackTotalHits(t -> t.enabled(exact))));
    }

    public DocumentSearchResult next(String after, String field) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .sort(sortOptions(field, "asc"))
                .searchAfter(FieldValue.of(after))
                .size(1)));
    }

    public DocumentSearchResult highlight(String keyword) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.match(m -> m
                        .field("title.tokens")
                        .query(FieldValue.of(keyword))))
                .highlight(h -> h.fields("title.tokens", f -> f))
                .size(10)));
    }

    public DocumentSearchResult facets(String keyword) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.match(m -> m
                        .field("title.tokens")
                        .query(FieldValue.of(keyword))))
                .aggregations("by_item", a -> a.terms(t -> t.field("item_id").size(10)))
                .aggregations("item_length", a -> a.stats(st -> st.script(si -> si
                        .source("doc['item_id'].value.length()"))))
                .size(0)));
    }

    public DocumentSearchResult filteredFacets(String documentId) throws IOException {
        return execute(SearchRequest.of(s -> s
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.matchAll(m -> m))
                .postFilter(q -> q.term(t -> t.field("item_id").value(documentId)))
                .aggregations("by_item", a -> a.terms(t -> t.field("item_id").size(10)))
                .size(10)));
    }

    public DocumentSearchResult export(List<String> fields, List<String> exclude, boolean includeSource)
            throws IOException {
        return execute(SearchRequest.of(s -> {
            s.index(ElasticsearchProperties.DEFAULT_INDEX)
                    .query(q -> q.matchAll(m -> m))
                    .size(10);
            if (!includeSource) {
                s.source(sc -> sc.fetch(false));
            } else if (fields != null && !fields.isEmpty()) {
                s.source(sc -> sc.filter(f -> f.includes(fields)));
            } else if (exclude != null && !exclude.isEmpty()) {
                s.source(sc -> sc.filter(f -> f.excludes(exclude)));
            }
            return s;
        }));
    }

    public DocumentSearchResult sort(String field, String order, String secondField, String secondOrder)
            throws IOException {
        return execute(SearchRequest.of(s -> {
            s.index(ElasticsearchProperties.DEFAULT_INDEX)
                    .query(q -> q.matchAll(m -> m))
                    .size(10);
            s.sort(sortOptions(field, order));
            if (secondField != null) {
                s.sort(sortOptions(secondField, secondOrder));
            }
            return s;
        }));
    }

    public long count(String keyword) throws IOException {
        CountRequest request = CountRequest.of(c -> c
                .index(ElasticsearchProperties.DEFAULT_INDEX)
                .query(q -> q.match(m -> m
                        .field("title.tokens")
                        .query(FieldValue.of(keyword)))));
        return client.count(request).count();
    }

    public long countAll() throws IOException {
        return client.count(CountRequest.of(c -> c
                .index(ElasticsearchProperties.DEFAULT_INDEX))).count();
    }

    private DocumentSearchResult execute(SearchRequest request) throws IOException {
        return toResult(client.search(request, JsonNode.class));
    }

    private DocumentSearchResult toResult(SearchResponse<JsonNode> response) {
        List<DocumentHit> documents = response.hits().hits().stream()
                .map(this::toHit)
                .toList();

        long total = response.hits().total() == null ? documents.size() : response.hits().total().value();
        String relation = response.hits().total() == null
                ? "eq"
                : response.hits().total().relation().jsonValue();

        Map<String, Object> facets = new LinkedHashMap<>();
        if (response.aggregations() == null) {
            return new DocumentSearchResult(documents, total, relation,
                    (int) response.took(), response.timedOut(), facets);
        }
        Aggregate byItem = response.aggregations().get("by_item");
        if (byItem != null && byItem.isSterms()) {
            facets.put("byItem", byItem.sterms().buckets().array().stream()
                    .map(b -> Map.of("key", fieldValue(b.key()), "count", b.docCount()))
                    .toList());
        }
        Aggregate itemLength = response.aggregations().get("item_length");
        if (itemLength != null && itemLength.isStats()) {
            facets.put("item_length", Map.of(
                    "count", itemLength.stats().count(),
                    "min", itemLength.stats().min(),
                    "max", itemLength.stats().max(),
                    "avg", itemLength.stats().avg(),
                    "sum", itemLength.stats().sum()));
        }

        return new DocumentSearchResult(
                documents,
                total,
                relation,
                (int) response.took(),
                response.timedOut(),
                facets);
    }

    private DocumentHit toHit(Hit<JsonNode> hit) {
        Map<String, Object> source = hit.source() == null
                ? Map.of()
                : objectMapper.convertValue(hit.source(), new TypeReference<Map<String, Object>>() {
                });
        List<Object> sortValues = (hit.sort() == null ? List.<FieldValue>of() : hit.sort()).stream()
                .map(this::fieldValue)
                .filter(Objects::nonNull)
                .toList();
        return new DocumentHit(
                hit.id(),
                hit.score(),
                sortValues,
                source,
                hit.highlight() == null ? Map.of() : hit.highlight());
    }

    private Object fieldValue(FieldValue value) {
        if (value.isString()) {
            return value.stringValue();
        }
        if (value.isLong()) {
            return value.longValue();
        }
        if (value.isDouble()) {
            return value.doubleValue();
        }
        if (value.isBoolean()) {
            return value.booleanValue();
        }
        return null;
    }

    private SortOptions sortOptions(String field, String order) {
        SortOrder sortOrder = "desc".equalsIgnoreCase(order) ? SortOrder.Desc : SortOrder.Asc;
        return SortOptions.of(s -> s.field(f -> f.field(field).order(sortOrder)));
    }
}
