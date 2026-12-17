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

package eu.cdevreeze.yaidom4j.misc;

import eu.cdevreeze.yaidom4j.dom.GreenNodeBuilders;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.io.DocumentParser;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.namespace.QName;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functional update test.
 * <p>
 * This is not a unit test.
 *
 * @author Chris de Vreeze
 */
class UpdateTest {

    @Test
    void testUpdateChildElements() {
        GreenNodes.Element element = createElement("/ones.xml");

        GreenNodes.Element updatedElement = GreenNodeBuilders.ElementBuilder.of(element).transformChildElements(e ->
                new GreenNodeBuilders.ElementBuilder(
                        new QName("onesChild"),
                        e.attributes(),
                        e.namespaceScope(),
                        e.children()
                )
        ).build();

        assertEquals(
                Set.of(new QName("onesChild")),
                updatedElement.childElementStream().map(GreenNodes.Element::name).collect(Collectors.toSet())
        );
        assertEquals(
                Set.of(new QName("grandchild"), new QName("number")),
                updatedElement.childElementStream()
                        .flatMap(GreenNodes.Element::descendantElementStream)
                        .map(GreenNodes.Element::name)
                        .collect(Collectors.toSet())
        );
    }

    @Test
    void testEquivalentTransformationAndUpdate() {
        GreenNodes.Element element = createElement("/ones.xml");

        GreenNodes.Element updatedElement = GreenNodeBuilders.ElementBuilder.of(element)
                .transformDescendantOrSelfElements(this::addOneToElement)
                .build();

        assertTrue(
                updatedElement.descendantOrSelfElementStream().allMatch(e ->
                        e.text().isBlank() || Integer.parseInt(e.text()) == 2
                )
        );
    }

    private GreenNodeBuilders.ElementBuilder addOneToElement(GreenNodeBuilders.ElementBuilder elem) {
        if (elem.text().isBlank()) {
            return elem;
        } else {
            return elem.withChildren(
                    List.of(
                            new GreenNodeBuilders.TextBuilder(
                                    String.valueOf(Integer.parseInt(elem.text()) + 1)
                            )
                    )
            );
        }
    }

    private GreenNodes.Element createElement(String classPathResource) {
        InputStream is = UpdateTest.class.getResourceAsStream(classPathResource);
        DocumentParser docParser = DocumentParsers.builder().removingInterElementWhitespace().build();
        return docParser.parse(new InputSource(is)).documentElement().greenTreeNode();
    }
}
