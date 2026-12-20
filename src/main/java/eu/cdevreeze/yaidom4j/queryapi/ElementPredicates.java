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

package eu.cdevreeze.yaidom4j.queryapi;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import java.util.function.Predicate;

/**
 * Generic element predicate API.
 *
 * @author Chris de Vreeze
 */
public class ElementPredicates {

    private ElementPredicates() {
        // Non-instantiable
    }

    // Below we sometimes try to benefit from escape analysis, given that this code is typically run quite a lot of times.
    // For more on escape analysis, see e.g. https://medium.com/@AlexanderObregon/the-purpose-and-mechanics-of-escape-analysis-in-the-jvm-f02c17860b8c.
    // Still, the Stream pipeline code may be too high level for a code hotspot.
    // Also, GreenTreeElementApi might be too generic for such optimizations.

    public static Predicate<GreenTreeElementApi<?>> hasName(QName name) {
        return e -> e.elementName().equals(name);
    }

    public static Predicate<GreenTreeElementApi<?>> hasName(String namespace, String localName) {
        return e -> e.elementName().getNamespaceURI().equals(namespace) && e.elementName().getLocalPart().equals(localName);
    }

    public static Predicate<GreenTreeElementApi<?>> hasName(String noNamespaceName) {
        return hasName(XMLConstants.NULL_NS_URI, noNamespaceName);
    }

    public static Predicate<GreenTreeElementApi<?>> hasLocalName(String localName) {
        return e -> e.elementName().getLocalPart().equals(localName);
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeWithName(QName attrName) {
        return e -> e.attributeOption(attrName).isPresent();
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeWithName(String attrNamespace, String attrLocalName) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNamespace, attrLocalName);
        return e -> e.attributeOption(attrName).isPresent();
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeWithName(String attrNoNamespaceName) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNoNamespaceName);
        return e -> e.attributeOption(attrName).isPresent();
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(QName attrName, Predicate<String> attrValuePredicate) {
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && attrValuePredicate.test(kv.getValue()));
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(String attrNamespace, String attrLocalName, Predicate<String> attrValuePredicate) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNamespace, attrLocalName);
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && attrValuePredicate.test(kv.getValue()));
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(String attrNoNamespaceName, Predicate<String> attrValuePredicate) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNoNamespaceName);
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && attrValuePredicate.test(kv.getValue()));
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(QName attrName, String attrValue) {
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && kv.getValue().equals(attrValue));
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(String attrNamespace, String attrLocalName, String attrValue) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNamespace, attrLocalName);
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && kv.getValue().equals(attrValue));
    }

    public static Predicate<GreenTreeElementApi<?>> hasAttributeValue(String attrNoNamespaceName, String attrValue) {
        // Escape analysis might detect the non-escaping QName creation, and therefore prevent normal heap object creation
        QName attrName = new QName(attrNoNamespaceName);
        return e -> e.attributes().entrySet().stream()
                .anyMatch(kv -> kv.getKey().equals(attrName) && kv.getValue().equals(attrValue));
    }

    public static Predicate<GreenTreeElementApi<?>> hasOnlyText(Predicate<String> textPredicate) {
        return e -> e.hasOnlyTextChildren() && textPredicate.test(e.text());
    }

    public static Predicate<GreenTreeElementApi<?>> hasOnlyText(String text) {
        return hasOnlyText(s -> s.equals(text));
    }

    public static Predicate<GreenTreeElementApi<?>> hasOnlyTextAfterStripping(String text) {
        return hasOnlyText(s -> s.strip().equals(text));
    }
}
