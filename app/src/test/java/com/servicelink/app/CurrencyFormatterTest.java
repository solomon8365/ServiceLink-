package com.servicelink.app;

import static org.junit.Assert.assertEquals;

import com.servicelink.app.utils.CurrencyFormatter;

import org.junit.Test;

public class CurrencyFormatterTest {

    @Test
    public void format_defaultsToEtb_andPreservesExplicitUsd() {
        assertEquals("1,500 ETB", CurrencyFormatter.format(1500.0, null));
        assertEquals("1,500 ETB / visit", CurrencyFormatter.format(1500.0, "", "/ visit"));
        assertEquals("1,500.50 ETB", CurrencyFormatter.format(1500.5, "ETB"));
        assertEquals("$1,500.00", CurrencyFormatter.format(1500.0, "USD"));
        assertEquals("$120.00 / hour", CurrencyFormatter.format(120.0, "usd", "/ hour"));
    }
}
