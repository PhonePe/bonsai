/*
 *  Copyright (c) 2025 Original Author(s), PhonePe India Pvt. Ltd.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package com.phonepe.commons.bonsai.json.eval;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.TypeRef;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads typed value lists from a {@link DocumentContext} without paying for a Jackson round trip when the values
 * already have the requested type.
 * <p>
 * {@code DocumentContext.read(String, TypeRef)} always converts the result through the mapping provider
 * ({@code ObjectMapper#convertValue}) and re-resolves the path string through JsonPath's small global cache. Both are
 * hot on every filter evaluation, so this reader compiles each path once and only falls back to the converting read
 * when an element is not already an instance of the requested type (preserving coercion such as {@code "5"} to a number).
 * <p>
 * The returned list may be backed by the document's own values and must be treated as read-only.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class JsonPathReader {

    /* bounds memory if paths are ever generated dynamically; beyond this, paths are compiled per call */
    private static final int MAX_CACHED_PATHS = 10_000;

    private static final Map<String, JsonPath> COMPILED_PATHS = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    static <T> List<T> read(final DocumentContext document,
                     final String path,
                     final TypeRef<List<T>> typeRef,
                     final Class<?> elementType) {
        final JsonPath compiled = compile(path);
        final Object raw = document.read(compiled);
        if (raw instanceof List<?> values && allInstancesOf(values, elementType)) {
            return (List<T>) values;
        }
        return document.read(path, typeRef);
    }

    private static JsonPath compile(final String path) {
        final JsonPath cached = COMPILED_PATHS.get(path);
        if (cached != null) {
            return cached;
        }
        final JsonPath compiled = JsonPath.compile(path);
        if (COMPILED_PATHS.size() < MAX_CACHED_PATHS) {
            COMPILED_PATHS.putIfAbsent(path, compiled);
        }
        return compiled;
    }

    private static boolean allInstancesOf(final List<?> values, final Class<?> elementType) {
        if (elementType == Object.class) {
            return true;
        }
        for (final Object value : values) {
            if (value != null && !elementType.isInstance(value)) {
                return false;
            }
        }
        return true;
    }
}
