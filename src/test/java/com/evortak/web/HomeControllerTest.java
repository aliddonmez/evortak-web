package com.evortak.web;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HomeControllerTest {

    @Test
    void homeReturnsIndexView() {
        assertEquals("index", new HomeController().home());
    }
}
