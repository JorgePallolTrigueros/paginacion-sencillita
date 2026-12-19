package com.example.demopagination;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:privado;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=test",
        "spring.datasource.password="
})
@ActiveProfiles("mysql")
class PrivateDirectoryTests {
    private static final String PASSWORD = UUID.randomUUID().toString();
    private MockMvc web;

    @DynamicPropertySource
    static void credentials(DynamicPropertyRegistry registry) {
        registry.add("INDICE_USER", () -> "reader");
        registry.add("INDICE_PASSWORD", () -> PASSWORD);
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired JdbcClient jdbc) {
        web = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.sql("CREATE TABLE IF NOT EXISTS customer(id BIGINT PRIMARY KEY, name VARCHAR(100), description VARCHAR(100))").update();
        jdbc.sql("MERGE INTO customer KEY(id) VALUES(7, 'Ficha simulada', 'Ensayo de acceso')").update();
    }

    @Test
    void anonymousUsersCannotReadRecords() throws Exception {
        web.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"))
                .andExpect(content().string(not(containsString("Ficha simulada"))));
        web.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("_csrf")));
        web.perform(formLogin().user("reader").password("invalid")).andExpect(unauthenticated());
        web.perform(post("/login").param("username", "reader").param("password", PASSWORD))
                .andExpect(status().isForbidden());
    }

    @Test
    void deniesOtherRolesAndRestrictsReaderAccessToTheDirectory() throws Exception {
        web.perform(get("/").with(user("guest").roles("GUEST"))).andExpect(status().isForbidden());
        web.perform(get("/data/estudios.json").with(user("reader").roles("READER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void readerSeesOnlyPrivateDataAndCanEndTheSession() throws Exception {
        var session = (MockHttpSession) web.perform(formLogin().user("reader").password(PASSWORD))
                .andExpect(authenticated()).andReturn().getRequest().getSession(false);
        web.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(model().attribute("demo", false))
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("id=\"unidad\">registro</span>")))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(content().string(containsString("Ficha simulada")))
                .andExpect(content().string(not(containsString("Lumbre Norte"))))
                .andExpect(content().string(containsString("Cerrar sesión")))
                .andExpect(content().string(containsString("_csrf")));
        web.perform(post("/").session(session).with(csrf())).andExpect(status().isForbidden());
        web.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        web.perform(post("/logout").session(session).with(csrf())).andExpect(status().is3xxRedirection());
        assertTrue(session.isInvalid());
    }
}
