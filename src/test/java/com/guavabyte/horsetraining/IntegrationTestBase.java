package com.guavabyte.horsetraining;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

// Shared setup for all integration tests. Keeping the configuration identical
// lets Spring start the app (and the PostgreSQL container) once for every class.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
public abstract class IntegrationTestBase {
}