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

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.InvalidPathException;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.TypeRef;
import com.jayway.jsonpath.spi.json.JacksonJsonProvider;
import com.jayway.jsonpath.spi.mapper.JacksonMappingProvider;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class JsonPathReaderTest {

    private static final TypeRef<List<Number>> NUMBERS = new TypeRef<>() {
    };
    private static final TypeRef<List<String>> STRINGS = new TypeRef<>() {
    };
    private static final TypeRef<List<Object>> OBJECTS = new TypeRef<>() {
    };

    private static DocumentContext document;

    @BeforeAll
    static void setUp() {
        final Configuration configuration = Configuration.builder()
                .jsonProvider(new JacksonJsonProvider())
                .mappingProvider(new JacksonMappingProvider())
                .options(Option.SUPPRESS_EXCEPTIONS, Option.ALWAYS_RETURN_LIST, Option.DEFAULT_PATH_LEAF_TO_NULL)
                .build();
        document = JsonPath.using(configuration).parse(Map.of(
                "name", "alice",
                "age", 30,
                "score", 4.5,
                "numericString", "42",
                "tags", List.of("a", "b"),
                "mixed", List.of(1, "2"),
                "flag", true,
                "nested", Map.of("id", "x1")));
    }

    @Test
    void sameResultAsConvertingReadWhenTypesMatch() {
        assertSameAsConvertingRead("$.name", STRINGS, String.class);
        assertSameAsConvertingRead("$.tags[*]", STRINGS, String.class);
        assertSameAsConvertingRead("$.age", NUMBERS, Number.class);
        assertSameAsConvertingRead("$.score", NUMBERS, Number.class);
        assertSameAsConvertingRead("$.nested", OBJECTS, Object.class);
        assertSameAsConvertingRead("$.nested.id", OBJECTS, Object.class);
        assertSameAsConvertingRead("$.flag", OBJECTS, Object.class);
    }

    @Test
    void fallsBackToCoercionWhenTypesDiffer() {
        Assertions.assertEquals(List.of(42), JsonPathReader.read(document, "$.numericString", NUMBERS, Number.class));
        Assertions.assertEquals(List.of("30"), JsonPathReader.read(document, "$.age", STRINGS, String.class));
        Assertions.assertEquals(List.of("true"), JsonPathReader.read(document, "$.flag", STRINGS, String.class));
        assertSameAsConvertingRead("$.mixed[*]", NUMBERS, Number.class);
        assertSameAsConvertingRead("$.mixed[*]", STRINGS, String.class);
    }

    @Test
    void missingPathYieldsNullElements() {
        assertSameAsConvertingRead("$.does.not.exist", OBJECTS, Object.class);
        assertSameAsConvertingRead("$.does.not.exist", STRINGS, String.class);
    }

    @Test
    void nonListResultFallsBackToConvertingRead() {
        final DocumentContext plain = JsonPath.using(Configuration.builder()
                                                             .jsonProvider(new JacksonJsonProvider())
                                                             .mappingProvider(new JacksonMappingProvider())
                                                             .build())
                .parse(Map.of("name", "alice"));
        final Class<? extends Throwable> expected =
                Assertions.assertThrows(RuntimeException.class, () -> plain.read("$.name", STRINGS)).getClass();
        Assertions.assertThrows(expected, () -> JsonPathReader.read(plain, "$.name", STRINGS, String.class));
    }

    @Test
    void invalidPathStillThrows() {
        Assertions.assertThrows(InvalidPathException.class,
                                () -> JsonPathReader.read(document, "$..[", OBJECTS, Object.class));
        Assertions.assertThrows(InvalidPathException.class,
                                () -> JsonPathReader.read(document, "$..[", OBJECTS, Object.class));
    }

    private static <T> void assertSameAsConvertingRead(final String path,
                                                       final TypeRef<List<T>> typeRef,
                                                       final Class<?> elementType) {
        Assertions.assertEquals(document.read(path, typeRef),
                                JsonPathReader.read(document, path, typeRef, elementType),
                                path);
    }
}
