# Tengence Elasticsearch Example

A minimal Spring Boot 3 application that queries **Tengence Search** through the [Tengence Elasticsearch Spring Boot Starter](https://github.com/tengence-team/tengence-elasticsearch-spring-boot-starter) 1.1.1.

If you use the official OpenSearch Java client instead, see the [Tengence OpenSearch example](https://github.com/tengence-team/tengence-opensearch-example).

The application code uses only the official `co.elastic.clients.elasticsearch.ElasticsearchClient`. It contains no Tengence imports: switching to Tengence Search changes only the dependency and configuration.

## Run

Requirements: Java 17+ and Maven.

```bash
export TENGENCE_ELASTICSEARCH_API_KEY="sk-..."
mvn spring-boot:run
```

The service listens on port `8081`. If that port is occupied:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=18081
```

Query it:

```bash
curl 'http://localhost:8081/search?keyword=搜索'
curl 'http://localhost:8081/count?keyword=搜索'
```

`/search` returns a trimmed, JSON-friendly view of the typed `SearchResponse`:

```json
{
  "total": 96,
  "relation": "eq",
  "took": 0,
  "timed_out": false,
  "hits": []
}
```

`/count` returns:

```json
{
  "count": 96,
  "_shards": {
    "total": 16,
    "successful": 16,
    "skipped": 0,
    "failed": 0
  }
}
```

Build a runnable JAR:

```bash
mvn clean package
java -jar target/tengence-elasticsearch-example-1.1.1.jar
```

## Configuration

`src/main/resources/application.yml`:

```yaml
server:
  port: 8081

tengence:
  elasticsearch:
    uris: ${TENGENCE_ELASTICSEARCH_URIS:https://api.tengence.com/v1/search}
    api-key: ${TENGENCE_ELASTICSEARCH_API_KEY}
```

| Environment variable | Default | Description |
| --- | --- | --- |
| `TENGENCE_ELASTICSEARCH_URIS` | `https://api.tengence.com/v1/search` | Tengence Search gateway URL; the full `/v1/search` path is required |
| `TENGENCE_ELASTICSEARCH_API_KEY` | required | Application API key |

## Document search API

`com.tengence.example.document` is a small business layer built only with the official typed client. It shows common document-retrieval patterns; no JSON is assembled by hand.

Full-text queries:

- `GET /documents/search` — bool query with optional id filters, quality range, sorting, highlighting and facets
- `GET /documents/match` — `match`
- `GET /documents/phrase` — `match_phrase`
- `GET /documents/phrase-prefix` — `match_phrase_prefix`
- `GET /documents/autocomplete` — `prefix`
- `GET /documents/typo` — `fuzzy`
- `GET /documents/query-string` — `query_string`
- `GET /documents/simple-query` — `simple_query_string`
- `GET /documents/similar` — `dis_max` over title and description

Term-level lookups:

- `GET /documents/lookup/ids` — `ids`
- `GET /documents/lookup/terms` — `terms`
- `GET /documents/range?min=0.3&max=0.32` — numeric `range`
- `GET /documents/with-title` — `exists`
- `GET /documents/wildcard` — `wildcard`
- `GET /documents/regexp` — `regexp`

Compound and scoring queries:

- `GET /documents/filter` — `bool.filter`
- `GET /documents/should` — `bool.should` with `minimum_should_match`
- `GET /documents/strict` — `bool.must` plus `must_not`
- `GET /documents/boost` — `boosting` with a down-ranked document
- `GET /documents/recommend` — `function_score`
- `GET /documents/script-filter` — script query

Pagination, source and presentation:

- `GET /documents/page?page=1&size=1` — `from` and `size`
- `GET /documents/empty` — `size=0`
- `GET /documents/total?exact=true` — `track_total_hits`
- `GET /documents/next?after=onboarding-1` — search-after style pagination
- `GET /documents/highlight` — highlighting
- `GET /documents/export?fields=title.value&includeSource=true` — source filtering
- `GET /documents/sort?field=item_id&order=asc` — explicit sort; Rank is skipped, Rerank still runs

Aggregations and count:

- `GET /documents/facets` — `terms` and `stats` aggregations
- `GET /documents/filtered-facets` — `post_filter` with aggregations
- `GET /documents/count?keyword=search` — count with a query
- `GET /documents/count-all` — count without a query

The search response is normalized into:

```json
{
  "documents": [{"id": "onboarding-1", "score": 1.0, "source": {}}],
  "total": 2,
  "relation": "eq",
  "took": 1,
  "timedOut": false,
  "facets": {}
}
```

## Limits

- Only read operations are demonstrated: `_search` and `_count`.
- `_msearch`, scroll and PIT are not exposed by the gateway.
- `from + size` above the gateway's result window is rejected by the gateway.
- `match_bool_prefix` is not included because the current OpenSearch index returns no hits for the sample data.

## License

Apache License 2.0.
