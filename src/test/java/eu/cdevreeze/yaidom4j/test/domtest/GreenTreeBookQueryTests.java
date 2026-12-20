/*
 * Copyright 2024-2026 Chris de Vreeze
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.cdevreeze.yaidom4j.test.domtest;

import module java.base;
import module java.xml;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.io.DocumentProducingSaxHandler;
import eu.cdevreeze.yaidom4j.jaxp.SaxParsers;
import eu.cdevreeze.yaidom4j.queryapi.ElementPredicates;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;

/**
 * Immutable green tree DOM query tests against books.xml file.
 * <p>
 * This is not a regular unit test, in that it assumes parsing etc. to work correctly.
 *
 * @author Chris de Vreeze
 */
class GreenTreeBookQueryTests extends AbstractBookQueryTests<GreenNodes.Element> {

    private static GreenNodes.@Nullable Element rootElement;

    @BeforeAll
    protected static void parseRootElement() {
        DocumentProducingSaxHandler saxHandler = new DocumentProducingSaxHandler();

        InputStream inputStream = GreenTreeBookQueryTests.class.getResourceAsStream("/books.xml");
        SaxParsers.parse(new InputSource(inputStream), saxHandler);
        rootElement = saxHandler.resultingDocument()
                .documentElement()
                .greenTreeNode()
                .removeInterElementWhitespace();
    }

    @Override
    protected GreenNodes.Element rootElement() {
        return Objects.requireNonNull(rootElement);
    }

    @Override
    protected BiFunction<String, String, Predicate<GreenNodes.Element>> hasName() {
        return (s, t) -> (Predicate<GreenNodes.Element>) (e -> ElementPredicates.hasName(s, t).test(e));
    }

    @Override
    protected Function<String, Predicate<GreenNodes.Element>> hasOnlyText() {
        return s -> (Predicate<GreenNodes.Element>) (e -> ElementPredicates.hasOnlyText(s).test(e));
    }

    @Override
    protected Function<String, Predicate<GreenNodes.Element>> hasOnlyTextAfterStripping() {
        return s -> (Predicate<GreenNodes.Element>) (e -> ElementPredicates.hasOnlyTextAfterStripping(s).test(e));
    }

    @Override
    protected BiFunction<String, String, Predicate<GreenNodes.Element>> hasAttributeValue() {
        return (s, t) -> (Predicate<GreenNodes.Element>) (e -> ElementPredicates.hasAttributeValue(s, t).test(e));
    }
}
