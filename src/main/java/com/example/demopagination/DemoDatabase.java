package com.example.demopagination;

import java.io.IOException;
import java.util.Arrays;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@Profile("!mysql")
class DemoDatabase {

    // La demo tiene su propia conexión. Nunca inicializa la base indicada para MySQL.
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase demoDataSource(JsonMapper mapper) throws IOException {
        var data = new ClassPathResource("data/estudios.json").getContentAsByteArray();
        Studio[] studios = mapper.readValue(data, Studio[].class);
        var source = new EmbeddedDatabaseBuilder().generateUniqueName(true).setType(EmbeddedDatabaseType.H2).build();
        try {
            var jdbc = new JdbcTemplate(source);
            jdbc.execute("""
                CREATE TABLE customer (
                    id BIGINT PRIMARY KEY, name VARCHAR(150) NOT NULL, description VARCHAR(500) NOT NULL,
                    disciplina VARCHAR(60) NOT NULL, search_name VARCHAR(150), search_description VARCHAR(500)
                )
                """);
            jdbc.batchUpdate("""
                INSERT INTO customer (id, name, description, disciplina, search_name, search_description)
                VALUES (?, ?, ?, ?, ?, ?)
                """, Arrays.stream(studios).map(s -> new Object[] {
                    s.id(), s.name(), s.description(), s.disciplina(),
                    Directory.fold(s.name()), Directory.fold(s.description())
                }).toList());
            return source;
        } catch (RuntimeException error) {
            source.shutdown();
            throw error;
        }
    }
}
