package com.eka.test.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import java.util.UUID;

@SpringBootTest
@ContextConfiguration(classes = {TestApplication.class, TestBeansConfig.class})
public abstract class BaseIntegrationTest {

    protected UUID randomId() {
        return UUID.randomUUID();
    }

    protected String randomString() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
