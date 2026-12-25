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

import eu.cdevreeze.yaidom4j.dom.DocBuilder;
import eu.cdevreeze.yaidom4j.dom.Document;
import eu.cdevreeze.yaidom4j.dom.ElementBuilder;
import eu.cdevreeze.yaidom4j.dom.GreenNodes;
import eu.cdevreeze.yaidom4j.io.DocumentParsers;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;

import static eu.cdevreeze.yaidom4j.dom.NodeBuilder.elem;
import static eu.cdevreeze.yaidom4j.queryapi.ElementPredicates.hasAttributeValue;
import static eu.cdevreeze.yaidom4j.queryapi.ElementPredicates.hasName;
import static eu.cdevreeze.yaidom4j.test.domtest.NodeBuilderTests.SchemaElementBuilders.*;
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

    // Template document. Fill in the children of complexType ProductType.
    // Note that this also illustrates an alternative to XSLT for "templating".
    // The template is a plain XML string, and yaidom4j ElementBuilder objects fill in the details.
    private static final String DOC_TEMPLATE = """
            <xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema"
                       xmlns="http://example.org/prod"
                       targetNamespace="http://example.org/prod">
                <xs:complexType name="ItemsType">
                    <xs:sequence>
                        <xs:element name="product" type="ProductType"/>
                    </xs:sequence>
                </xs:complexType>
                <xs:complexType name="ProductType"></xs:complexType>
                <xs:complexType name="SizeType">
                    <xs:simpleContent>
                        <xs:extension base="xs:integer">
                            <xs:attribute name="system" type="xs:string"/>
                        </xs:extension>
                    </xs:simpleContent>
                </xs:complexType>
                <xs:complexType name="ColorType">
                    <xs:attribute name="value" type="xs:string"/>
                </xs:complexType>
            </xs:schema>
            """;

    private static Document parseDocument(InputSource inputSource) {
        return DocumentParsers.builder().removingInterElementWhitespace().build()
                .parse(inputSource);
    }

    private static Document parseReferenceDocument() {
        InputStream inputStream = NodeBuilderTests.class.getResourceAsStream("/schema/chapter04prod.xsd");
        return parseDocument(new InputSource(inputStream));
    }

    @Test
    void testCorrectlyCreateSameDocument() {
        GreenNodes.Element element = createSchemaElement();

        Document referenceDoc = parseReferenceDocument();

        assertEquals(referenceDoc.greenTreeNode().documentElement().toGreenClarkNode(), element.toGreenClarkNode());
        // Missing default namespace in our created XML tree
        assertNotEquals(referenceDoc.greenTreeNode().documentElement(), element);
        assertEquals(
                removeDefaultNamespace(referenceDoc.greenTreeNode().documentElement()),
                element
        );
        assertEquals(referenceDoc.greenTreeNode().documentElement(), addDefaultNamespace(element, TNS));
    }

    @Test
    void testCorrectlyRecreatePartOfDocument() {
        Document referenceDoc = parseReferenceDocument();

        GreenNodes.Element element = DocBuilder.of(referenceDoc.greenTreeNode())
                .documentElement()
                .transformDescendantElements(e ->
                        hasName(XS_NS, "complexType").test(e) &&
                                hasAttributeValue("name", "ProductType").test(e) ?
                                e.withChildren(
                                        List.of(
                                                xsSequence(
                                                        xsElement("number", "xs:integer"),
                                                        xsElement("name", "xs:string"),
                                                        xsElement("size", "SizeType"),
                                                        xsElement("color", "ColorType")
                                                )
                                        )
                                ) :
                                e
                ).build();

        assertEquals(referenceDoc.greenTreeNode().documentElement().toGreenClarkNode(), element.toGreenClarkNode());
        // Missing default namespace in our created XML tree
        assertNotEquals(referenceDoc.greenTreeNode().documentElement(), element);
        assertEquals(
                removeDefaultNamespace(referenceDoc.greenTreeNode().documentElement()),
                removeDefaultNamespace(element)
        );
        assertEquals(referenceDoc.greenTreeNode().documentElement(), addDefaultNamespace(element, TNS));
    }

    @Test
    void testCorrectlyRecreatePartOfDocumentFromTemplate() {
        Document referenceDoc = parseReferenceDocument();

        InputStream inputStream = new ByteArrayInputStream(DOC_TEMPLATE.getBytes());
        Document templateDoc = parseDocument(new InputSource(inputStream));

        GreenNodes.Element element = DocBuilder.of(templateDoc.greenTreeNode())
                .documentElement()
                .transformDescendantElements(e ->
                        hasName(XS_NS, "complexType").test(e) &&
                                hasAttributeValue("name", "ProductType").test(e) ?
                                e.withChildren(
                                        List.of(
                                                xsSequence(
                                                        xsElement("number", "xs:integer"),
                                                        xsElement("name", "xs:string"),
                                                        xsElement("size", "SizeType"),
                                                        xsElement("color", "ColorType")
                                                )
                                        )
                                ) :
                                e
                ).build();

        assertEquals(referenceDoc.greenTreeNode().documentElement().toGreenClarkNode(), element.toGreenClarkNode());
        // Missing default namespace in our created XML tree
        assertNotEquals(referenceDoc.greenTreeNode().documentElement(), element);
        assertEquals(
                removeDefaultNamespace(referenceDoc.greenTreeNode().documentElement()),
                removeDefaultNamespace(element)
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
        return xsSchema()
                .plusAttribute("targetNamespace", "http://example.org/prod")
                .plusChildren(
                        xsComplexType("ItemsType")
                                .plusChild(
                                        xsSequence(xsElement("product", "ProductType"))
                                ),
                        xsComplexType("ProductType")
                                .plusChild(
                                        xsSequence(
                                                xsElement("number", "xs:integer"),
                                                xsElement("name", "xs:string"),
                                                xsElement("size", "SizeType"),
                                                xsElement("color", "ColorType")
                                        )
                                ),
                        xsComplexType("SizeType")
                                .plusChild(
                                        xsSimpleContent(
                                                xsExtension("xs:integer")
                                                        .plusChild(xsAttribute("system", "xs:string"))
                                        )
                                ),
                        xsComplexType("ColorType")
                                .plusChild(xsAttribute("value", "xs:string"))
                )
                .build();
    }

    /**
     * Easy to use {@link ElementBuilder} factory methods to use for schema creation.
     * <p>
     * This class is quite trivial, but still helpful in order to easily create XSD trees.
     */
    public static class SchemaElementBuilders {

        private static final QName NAME_QNAME = new QName("name");
        private static final QName TYPE_QNAME = new QName("type");
        private static final QName BASE_QNAME = new QName("base");

        private static final QName XS_SCHEMA_QNAME = new QName(XS_NS, "schema", "xs");
        private static final QName XS_ELEMENT_QNAME = new QName(XS_NS, "element", "xs");
        private static final QName XS_ATTRIBUTE_QNAME = new QName(XS_NS, "attribute", "xs");
        private static final QName XS_COMPLEX_TYPE_QNAME = new QName(XS_NS, "complexType", "xs");
        private static final QName XS_SEQUENCE_QNAME = new QName(XS_NS, "sequence", "xs");
        private static final QName XS_SIMPLE_CONTENT_QNAME = new QName(XS_NS, "simpleContent", "xs");
        private static final QName XS_EXTENSION_QNAME = new QName(XS_NS, "extension", "xs");

        private SchemaElementBuilders() {
            // Non-instantiable
        }

        public static ElementBuilder xsSchema() {
            return elem(XS_SCHEMA_QNAME);
        }

        public static ElementBuilder xsComplexType(String name) {
            return elem(XS_COMPLEX_TYPE_QNAME).plusAttribute(NAME_QNAME, name);
        }

        public static ElementBuilder xsElement(String name, String type) {
            return elem(XS_ELEMENT_QNAME)
                    .plusAttribute(NAME_QNAME, name)
                    .plusAttribute(TYPE_QNAME, type);
        }

        public static ElementBuilder xsAttribute(String name, String type) {
            return elem(XS_ATTRIBUTE_QNAME)
                    .plusAttribute(NAME_QNAME, name)
                    .plusAttribute(TYPE_QNAME, type);
        }

        public static ElementBuilder xsSequence(ElementBuilder... childElements) {
            return elem(XS_SEQUENCE_QNAME).plusChildren(childElements);
        }

        public static ElementBuilder xsExtension(String base) {
            return elem(XS_EXTENSION_QNAME).plusAttribute(BASE_QNAME, base);
        }

        public static ElementBuilder xsSimpleContent(ElementBuilder... childElements) {
            return elem(XS_SIMPLE_CONTENT_QNAME).plusChildren(childElements);
        }
    }
}
