# Tengence Elasticsearch Example

A minimal Spring Boot 3 application that queries **Tengence Search** through the [Tengence Elasticsearch Spring Boot Starter](https://github.com/tengence-team/tengence-elasticsearch-spring-boot-starter) 1.1.0.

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
java -jar target/tengence-elasticsearch-example-1.1.0.jar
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

## What it demonstrates

- Spring Boot auto-configuration of the official `ElasticsearchClient`.
- Bearer API key authentication.
- The fixed logical index `tengence`.
- Standard `client.search(request, JsonNode.class)`, including the starter's response normalization.
- Standard `client.count(request)`, returning the total number of matching documents.
- Gateway error bodies surfaced as typed `ElasticsearchException` errors.

## Limits

- Only read operations are demonstrated: `_search` and `_count`.
- `_msearch` is not supported by the gateway and is rejected explicitly.
- `match_all` and `exists` queries are not supported by the gateway.
- Aggregations, scroll/PIT, and write APIs are outside this starter's scope.
- A count request must include a DSL `query`; the `q` parameter is rejected.

See the starter guide for the complete compatibility matrix.

## License

Apache License 2.0.
