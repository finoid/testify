package io.github.finoid.testify.snapshot;

import io.github.finoid.testify.core.type.UnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class DeterministicCollectionModuleUnitTest extends UnitTest {
    private final JsonMapper jsonMapper = JsonMapper.builder()
        .addModule(new DeterministicCollectionModule())
        .build();

    @Test
    void givenList_whenSerialized_thenOrderIsKept() {
        Assertions.assertEquals("[\"c\",\"a\",\"b\"]", jsonMapper.writeValueAsString(List.of("c", "a", "b")));
    }

    @Test
    void givenSet_whenSerialized_thenElementsAreSorted() {
        Assertions.assertEquals("[\"a\",\"b\",\"c\"]", jsonMapper.writeValueAsString(Set.of("c", "a", "b")));
    }

    @Test
    void givenSetWithNull_whenSerialized_thenNullIsKeptLast() {
        Assertions.assertEquals("[\"a\",\"b\",null]", jsonMapper.writeValueAsString(new HashSet<>(Arrays.asList("b", null, "a"))));
    }

    @Test
    void givenListWithNull_whenSerialized_thenNullIsKept() {
        Assertions.assertEquals("[\"b\",null,\"a\"]", jsonMapper.writeValueAsString(Arrays.asList("b", null, "a")));
    }
}
