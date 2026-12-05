package io.github.finoid.testify.snapshot;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Set;

/**
 * A custom Jackson module that ensures sets are serialized in a **deterministic order**.
 * This module replaces the default Jackson serialization of {@link Set} types
 * by converting them into sorted arrays before serialization. This helps create
 * consistent JSON snapshots, preventing variations due to unordered sets.
 * <p>
 * Other collections, such as lists, keep their order, since their order is meaningful and should be part of the snapshot.
 * Null elements are kept and sorted last.
 * <p>
 * If sorting is not possible (e.g., due to non-comparable elements), the set
 * will be serialized in its original order, and a warning will be logged.
 */
@Slf4j
public class DeterministicCollectionModule extends SimpleModule {
    @SuppressWarnings("this-escape")
    public DeterministicCollectionModule() {
        addSerializer(Set.class, new SetSerializer());
    }

    /**
     * Sets get converted into a sorted Object[].  This then gets serialized using the default Array serializer.
     */
    private static class SetSerializer<T> extends ValueSerializer<Set<T>> {
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static final Comparator<Object> NATURAL_ORDER_NULLS_LAST =
            Comparator.nullsLast((first, second) -> ((Comparable) first).compareTo(second));

        /**
         * Serializes a {@link Set} into a sorted {@code Object[]} for deterministic output.
         *
         * @param value the set to be serialized
         * @param gen   the JSON generator
         * @param ctxt  the serialization context
         */
        @Override
        public void serialize(final Set value, final tools.jackson.core.JsonGenerator gen, final SerializationContext ctxt)
            throws JacksonException {
            if (value == null) {
                ctxt.getDefaultNullValueSerializer().serialize(null, gen, ctxt);
            } else {
                ctxt.findTypedValueSerializer(Object[].class, true).serialize(convert(value), gen, ctxt);
            }
        }

        /**
         * Converts a set into a sorted array, or an unsorted array if sorting fails.
         *
         * @param value the set to be converted
         * @return a sorted array or an unsorted array if sorting fails
         */
        private Object[] convert(final Set<?> value) {
            final Object[] elements = value.toArray();

            try {
                Arrays.sort(elements, NATURAL_ORDER_NULLS_LAST);
            } catch (ClassCastException ex) {
                log.warn(
                    "Unable to sort() set - this may result in a non deterministic snapshot.\n"
                        + "Consider adding a custom serializer for this type via a custom Jackson module.\n"
                        + ex.getMessage());
                return value.toArray();
            }

            return elements;
        }
    }
}
