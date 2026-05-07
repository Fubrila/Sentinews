package com.sentinews.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ArticleSchemaRepair {

    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void repairArticleColumns() {
        if (!tableExists("articles")) {
            return;
        }

        Map<String, String> expectedTypes = new LinkedHashMap<>();
        expectedTypes.put("title", "varchar(512)");
        expectedTypes.put("summary", "text");
        expectedTypes.put("content", "text");
        expectedTypes.put("url", "varchar(2048)");
        expectedTypes.put("image_url", "varchar(2048)");
        expectedTypes.put("source", "varchar(255)");
        expectedTypes.put("author", "varchar(255)");
        expectedTypes.put("topic", "varchar(100)");

        expectedTypes.forEach(this::repairIfBytea);
    }

    private void repairIfBytea(String columnName, String targetType) {
        String dataType = jdbcTemplate.query(
                """
                select data_type
                from information_schema.columns
                where table_name = 'articles'
                  and column_name = ?
                """,
                rs -> rs.next() ? rs.getString("data_type") : null,
                columnName
        );

        if (!"bytea".equalsIgnoreCase(dataType)) {
            return;
        }

        String sql = "alter table articles alter column " + columnName
                + " type " + targetType
                + " using convert_from(" + columnName + ", 'UTF8')";
        jdbcTemplate.execute(sql);
        log.warn("Repaired articles.{} column from bytea to {}", columnName, targetType);
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject(
                """
                select count(*)
                from information_schema.tables
                where table_name = ?
                """,
                Integer.class,
                tableName
        );
        return count != null && count > 0;
    }
}
