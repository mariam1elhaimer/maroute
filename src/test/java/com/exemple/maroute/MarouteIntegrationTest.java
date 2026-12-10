package com.exemple.maroute;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Target(TYPE)
@Retention(RUNTIME)
@ActiveProfiles("test")
@AutoConfigureMockMvc
// Ne jamais appliquer create-drop à la base de l'application via SPRING_DATASOURCE_URL.
@SpringBootTest(properties = {
        "spring.datasource.url=${MAROUTE_TEST_URL:jdbc:h2:mem:maroute;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${MAROUTE_TEST_USER:sa}",
        "spring.datasource.password=${MAROUTE_TEST_PASSWORD:}"
})
public @interface MarouteIntegrationTest {
}
