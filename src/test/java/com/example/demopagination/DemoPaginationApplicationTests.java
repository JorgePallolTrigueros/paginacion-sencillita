package com.example.demopagination;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("demo")
class DemoPaginationApplicationTests {
    @Autowired Directory directory;
    private MockMvc web;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        web = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void demoUsesOnlyTheFictionalSample() throws Exception {
        web.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("demo", true))
                .andExpect(model().attribute("total", 40L))
                .andExpect(model().attribute("page", 1))
                .andExpect(model().attribute("pages", List.of(1, 2, 3, 4, 5)))
                .andExpect(content().string(containsString("Lumbre Norte")))
                .andExpect(content().string(not(containsString("Brújula Clara"))))
                .andExpect(content().string(not(containsString("Cerrar sesión"))))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        web.perform(get("/").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("from", 9L))
                .andExpect(model().attribute("to", 16L))
                .andExpect(content().string(containsString("Brújula Clara")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "1.5", "2147483648", "99999999999999999999999999999999999999"})
    void invalidPagesReturnTheFirstPage(String page) throws Exception {
        web.perform(get("/").param("page", page))
                .andExpect(status().isOk()).andExpect(model().attribute("page", 1));
    }

    @Test
    void validOutOfRangePagesStopAtTheLastPage() {
        var result = directory.find("2147483647", "", "");
        assertEquals(5, result.page());
        assertEquals(40, result.studios().getLast().id());
        var large = new Directory.Result(List.of(), 500, 3000, 24000L, "", "");
        assertEquals(List.of(498, 499, 500, 501, 502), large.links());
    }

    @Test
    void combinesBothFieldsWithTheDisciplineFilter() {
        assertEquals(1, directory.find("1", "   LUMBRE   ", "").total());
        var studio = directory.find("2", "SENALETICA", "Identidad");
        assertEquals(1, studio.studios().getFirst().id());
        assertEquals(1, studio.page());
        assertEquals(0, directory.find("1", "señalética", "Digital").total());
        assertEquals(8, directory.find("1", "", "Ilustración").total());
        assertEquals(40, directory.find("1", "", "no existe").total());
    }

    @Test
    void rendersFilteredResultsAndLoadsTheLocalAssets() throws Exception {
        web.perform(get("/").param("page", "7").param("q", "senaletica").param("disciplina", "Identidad"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("page", 1))
                .andExpect(model().attribute("q", "senaletica"))
                .andExpect(model().attribute("disciplina", "Identidad"))
                .andExpect(content().string(containsString("id=\"unidad\">estudio</span>")))
                .andExpect(content().string(containsString("Lumbre Norte")));
        for (String asset : List.of("/indice.css", "/indice.js", "/arte/1.svg", "/arte/portada.svg", "/favicon.svg")) {
            web.perform(get(asset)).andExpect(status().isOk());
        }
    }

    @Test
    void treatsWildcardsAsTextAndRendersAnEmptyPage() throws Exception {
        assertEquals(0, directory.find("1", "%", "").total());
        assertEquals(0, directory.find("1", "_", "").total());
        web.perform(get("/").param("page", "7").param("q", "sin coincidencias"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalPages", 0))
                .andExpect(model().attribute("pages", List.of()))
                .andExpect(model().attribute("from", 0L))
                .andExpect(model().attribute("to", 0L))
                .andExpect(content().string(containsString("Sin resultados")));
    }

    @Test
    void boundsAndEscapesUserSuppliedText() throws Exception {
        web.perform(get("/").param("q", "<b>tinta</b>"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;b&gt;tinta&lt;/b&gt;")))
                .andExpect(content().string(not(containsString("<b>tinta</b>"))));
        assertEquals("a".repeat(100), directory.find("1", "a".repeat(120), "").query());
    }

    @Test
    void doesNotPublishDataFilesOrAcceptWrites() throws Exception {
        web.perform(get("/data/estudios.json")).andExpect(status().isForbidden());
        web.perform(get("/mvc3_customer.sql")).andExpect(status().isForbidden());
        web.perform(post("/")).andExpect(status().isForbidden());
    }
}
