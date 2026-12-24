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

import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.dom.ElementBuilder;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.io.InputStream;

import static eu.cdevreeze.yaidom4j.dom.NodeBuilder.elem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Node builder tests.
 * <p>
 * This is not a regular unit test, in that it assumes parsing etc. to work correctly.
 *
 * @author Chris de Vreeze
 */
class NodeBuilderTests {

    private static final String XS_NS = "http://www.w3.org/2001/XMLSchema";
    private static final String TNS = "http://example.org/prod";

    private static Document parseReferenceDocument() {
        InputStream inputStream = NodeBuilderTests.class.getResourceAsStream("/schema/chapter04prod.xsd");
        return DocumentParsers.builder().removingInterElementWhitespace().build()
                .parse(new InputSource(inputStream));
    }

    @Test
    void testCreateCorrectElementBuilder() {
        GreenNodes.Element element = createSchemaElement();

        Document referenceDoc = parseReferenceDocument();

        assertEquals(referenceDoc.greenTreeNode().documentElement().toGreenClarkNode(), element.toGreenClarkNode());
        assertNotEquals(referenceDoc.greenTreeNode().documentElement(), element);
        assertEquals(
                removeDefaultNamespace(referenceDoc.greenTreeNode().documentElement()),
                element
        );
        assertEquals(referenceDoc.greenTreeNode().documentElement(), addDefaultNamespace(element, TNS));
    }

    private GreenNodes.Element removeDefaultNamespace(GreenNodes.Element element) {
        return ElementBuilder.of(element)
                .transformDescendantOrSelfElements(e -> new ElementBuilder(
                        e.name(),
                        e.attributes(),
                        e.namespaceScope().withoutDefaultNamespace(), // Unsafe in general, of course
                        e.children()
                ))
                .build();
    }

    private GreenNodes.Element addDefaultNamespace(GreenNodes.Element element, String namespace) {
        return ElementBuilder.of(element)
                .transformDescendantOrSelfElements(e -> new ElementBuilder(
                        e.name(),
                        e.attributes(),
                        e.namespaceScope().resolve(XMLConstants.DEFAULT_NS_PREFIX, namespace), // Unsafe in general, of course
                        e.children()
                ))
                .build();
    }

    private GreenNodes.Element createSchemaElement() {
        return elem(new QName(XS_NS, "schema", "xs"))
                .plusAttribute("targetNamespace", "http://example.org/prod")
                .plusChild(
                        xsComplexType("ItemsType")
                                .plusChild(
                                        xsSequence()
                                                .plusChild(xsElement("product", "ProductType"))
                                )
                )
                .plusChild(
                        xsComplexType("ProductType")
                                .plusChild(
                                        xsSequence()
                                                .plusChild(xsElement("number", "xs:integer"))
                                                .plusChild(xsElement("name", "xs:string"))
                                                .plusChild(xsElement("size", "SizeType"))
                                                .plusChild(xsElement("color", "ColorType"))
                                )
                )
                .plusChild(
                        xsComplexType("SizeType")
                                .plusChild(
                                        xsSimpleContent()
                                                .plusChild(
                                                        xsExtension("xs:integer")
                                                                .plusChild(xsAttribute("system", "xs:string"))
                                                )
                                )
                )
                .plusChild(
                        xsComplexType("ColorType")
                                .plusChild(xsAttribute("value", "xs:string"))
                )
                .build();
    }

    private ElementBuilder xsComplexType(String name) {
        return elem(new QName(XS_NS, "complexType", "xs"))
                .plusAttribute("name", name);
    }

    private ElementBuilder xsElement(String name, String type) {
        return elem(XS_NS, "element", "xs")
                .plusAttribute("name", name)
                .plusAttribute("type", type);
    }

    private ElementBuilder xsAttribute(String name, String type) {
        return elem(XS_NS, "attribute", "xs")
                .plusAttribute("name", name)
                .plusAttribute("type", type);
    }

    private ElementBuilder xsSequence() {
        return elem(new QName(XS_NS, "sequence", "xs"));
    }

    private ElementBuilder xsExtension(String base) {
        return elem(XS_NS, "extension", "xs")
                .plusAttribute("base", base);
    }

    private ElementBuilder xsSimpleContent() {
        return elem(new QName(XS_NS, "simpleContent", "xs"));
    }
}
