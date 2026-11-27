package com.java.eventticketingspring.support;

import com.jayway.jsonpath.JsonPath;

/** Tiny JSON-path helpers so tests read values without casts. */
public final class Json {

    private Json() {}

    public static long longAt(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    public static String stringAt(String json, String path) {
        return JsonPath.read(json, path);
    }
}
