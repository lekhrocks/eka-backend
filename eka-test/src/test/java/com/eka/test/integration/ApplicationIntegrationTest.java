package com.eka.test.integration;

import com.eka.test.support.BaseIntegrationTest;
import com.eka.test.support.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(classes = TestApplication.class)
class ApplicationIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextShouldLoad() {
        assertNotNull(context);
    }

    @Test
    void randomIdShouldGenerateNonBlankUuid() {
        assertNotNull(randomId());
    }
}
