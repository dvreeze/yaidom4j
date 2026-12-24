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

package eu.cdevreeze.yaidom4j.dom;

import eu.cdevreeze.yaidom4j.core.NamespaceScope;
import eu.cdevreeze.yaidom4j.internal.PreconditionUtil;
import eu.cdevreeze.yaidom4j.queryapi.GreenTreeElementApi;

import javax.xml.namespace.QName;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Element builder. See {@link NodeBuilder}.
 *
 * @author Chris de Vreeze
 */
public record ElementBuilder(
        QName name,
        Map<QName, String> attributes,
        NamespaceScope namespaceScope,
        List<CanBeChildBuilder> children
) implements CanBeChildBuilder, GreenTreeElementApi<ElementBuilder> {

    public ElementBuilder {
        // We want immutable collections of attributes and child nodes
        attributes = Map.copyOf(attributes);
        children = List.copyOf(children);

        Objects.requireNonNull(name);
        Objects.requireNonNull(namespaceScope);

        PreconditionUtil.checkArgument(
                namespaceScope.allowsElementName(name),
                String.format("Name '%s' not allowed by NamespaceScope %s", name, namespaceScope)
        );

        PreconditionUtil.checkArgument(attributes.keySet().stream().allMatch(namespaceScope::allowsAttributeName));
    }

    @Override
    public QName elementName() {
        return name;
    }

    @Override
    public Optional<String> attributeOption(QName attrName) {
        Objects.requireNonNull(attrName);

        return Optional.ofNullable(attributes().get(attrName));
    }

    @Override
    public String attribute(QName attrName) {
        Objects.requireNonNull(attrName);

        return attributeOption(attrName).orElseThrow();
    }

    @Override
    public boolean hasOnlyTextChildren() {
        return childStream().allMatch(n -> n instanceof TextBuilder);
    }

    @Override
    public String text() {
        return childStream(n -> n instanceof TextBuilder)
                .map(n -> (TextBuilder) n)
                .map(TextBuilder::value)
                .collect(Collectors.joining());
    }

    @Override
    public Stream<ElementBuilder> childElementStream() {
        return childStream().filter(NodeBuilder::isElementBuilder).map(NodeBuilder::asElementBuilder);
    }

    @Override
    public Stream<ElementBuilder> childElementStream(Predicate<? super ElementBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return childElementStream().filter(predicate);
    }

    @Override
    public Stream<ElementBuilder> descendantOrSelfElementStream() {
        Stream<ElementBuilder> selfStream = Stream.of(this);
        // Recursion
        return Stream.concat(
                selfStream,
                childElementStream().flatMap(ElementBuilder::descendantOrSelfElementStream)
        );
    }

    @Override
    public Stream<ElementBuilder> descendantOrSelfElementStream(Predicate<? super ElementBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return descendantOrSelfElementStream().filter(predicate);
    }

    @Override
    public Stream<ElementBuilder> descendantElementStream() {
        return childElementStream().flatMap(ElementBuilder::descendantOrSelfElementStream);
    }

    @Override
    public Stream<ElementBuilder> descendantElementStream(Predicate<? super ElementBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return descendantElementStream().filter(predicate);
    }

    @Override
    public Stream<ElementBuilder> topmostDescendantOrSelfElementStream(Predicate<? super ElementBuilder> predicate) {
        Objects.requireNonNull(predicate);

        if (predicate.test(this)) {
            return Stream.of(this);
        } else {
            // Recursion
            return childElementStream().flatMap(che -> che.topmostDescendantOrSelfElementStream(predicate));
        }
    }

    @Override
    public Stream<ElementBuilder> topmostDescendantElementStream(Predicate<? super ElementBuilder> predicate) {
        Objects.requireNonNull(predicate);

        return childElementStream().flatMap(che -> che.topmostDescendantOrSelfElementStream(predicate));
    }

    @Override
    public Stream<NodeBuilder> childStream() {
        return children.stream().map(n -> n);
    }

    public List<NamespaceBuilder> namespaceNodes() {
        return List.copyOf(
                namespaceScope().completeInScopeNamespaces()
                        .entrySet()
                        .stream()
                        .map(kv -> new NamespaceBuilder(kv.getKey(), kv.getValue()))
                        .toList()
        );
    }

    public List<AttributeBuilder> attributeNodes() {
        return List.copyOf(
                attributes.entrySet()
                        .stream()
                        .map(kv -> new AttributeBuilder(kv.getKey(), kv.getValue()))
                        .toList()
        );
    }

    /**
     * Functionally updates the name of this element.
     * <p>
     * If the new name has a namespace, it contributes to the in-scope namespaces. Assume this potentially
     * empty "extra" scope is called {@code extraScope}, then the following must hold or an exception is thrown:
     * {@snippet :
     * namespaceScope.subScopeOf(namespaceScope.resolve(extraScope)) &&
     *     extraScope.retainingDefaultNamespace().subScopeOf(namespaceScope)
     *}
     */
    public ElementBuilder withName(QName newName) {
        NamespaceScope extraScope = newName.getNamespaceURI().isEmpty() ?
                NamespaceScope.empty() :
                NamespaceScope.of(newName.getPrefix(), newName.getNamespaceURI());
        PreconditionUtil.checkArgument(
                namespaceScope.subScopeOf(namespaceScope.resolve(extraScope)) &&
                        extraScope.retainingDefaultNamespace().subScopeOf(namespaceScope),
                String.format("Conflicting with scope %s when using name %s ", namespaceScope(), newName)
        );
        NamespaceScope newScope = namespaceScope().resolve(extraScope);

        return new ElementBuilder(newName, attributes(), newScope, children());
    }

    /**
     * Functionally updates this element by replacing the collection of child nodes.
     * <p>
     * Note that this may introduce prefixed namespace undeclarations, which are not allowed in XML 1.0.
     */
    public ElementBuilder withChildren(List<CanBeChildBuilder> newChildren) {
        return new ElementBuilder(
                name(),
                attributes(),
                namespaceScope(),
                List.copyOf(newChildren)
        );
    }

    /**
     * Functionally adds a child node. See the remarks at {@link ElementBuilder#withChildren}.
     */
    public ElementBuilder plusChild(CanBeChildBuilder newChild) {
        return withChildren(
                Stream.concat(children.stream(), Stream.of(newChild)).toList()
        );
    }

    /**
     * Functionally adds 0 or more child nodes. See the remarks at {@link ElementBuilder#withChildren}.
     */
    public ElementBuilder plusChildren(List<CanBeChildBuilder> newChildren) {
        return withChildren(
                Stream.concat(children.stream(), newChildren.stream()).toList()
        );
    }

    /**
     * Functionally adds 0 or more child nodes. See the remarks at {@link ElementBuilder#withChildren}.
     */
    public ElementBuilder plusChildren(CanBeChildBuilder... newChildren) {
        return withChildren(
                Stream.concat(children.stream(), Arrays.stream(newChildren)).toList()
        );
    }

    /**
     * Convenience method to set a Text child as the only child node
     */
    public ElementBuilder withText(String textValue) {
        return withChildren(List.of(new TextBuilder(textValue)));
    }

    /**
     * Functionally updates this element by replacing the collection of attributes.
     * <p>
     * Prefixed attribute names contribute to the in-scope namespaces. Assume this potentially
     * empty "extra" scope is called {@code extraScope}, then the following must hold or an exception is thrown
     * (note that this extra scope does not contain the default namespace):
     * {@snippet :
     * namespaceScope.subScopeOf(namespaceScope.resolve(extraScope))
     *}
     */
    public ElementBuilder withAttributes(Map<QName, String> newAttributes) {
        Map<String, String> attrScope = newAttributes.keySet()
                .stream()
                .filter(qname -> !qname.getPrefix().isEmpty() && !qname.getNamespaceURI().isEmpty())
                .map(qname -> Map.entry(qname.getPrefix(), qname.getNamespaceURI()))
                .distinct()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
        NamespaceScope extraScope = NamespaceScope.from(attrScope);
        PreconditionUtil.checkArgument(
                namespaceScope.subScopeOf(namespaceScope.resolve(extraScope)),
                String.format("Conflicting with scope %s when using attribute names %s ", namespaceScope(), newAttributes.keySet())
        );
        NamespaceScope newScope = namespaceScope().resolve(extraScope);

        return new ElementBuilder(
                name(),
                Map.copyOf(newAttributes),
                newScope,
                children()
        );
    }

    /**
     * Functionally adds an attribute. See the remarks at {@link ElementBuilder#withAttributes}.
     */
    public ElementBuilder plusAttribute(QName attrName, String attrValue) {
        Map<QName, String> newAttributes = new HashMap<>(attributes());
        newAttributes.put(attrName, attrValue);
        return withAttributes(Map.copyOf(newAttributes));
    }

    /**
     * Returns {@code plusAttribute(new QName(attrName), attrValue)}.
     */
    public ElementBuilder plusAttribute(String attrName, String attrValue) {
        return plusAttribute(new QName(attrName), attrValue);
    }

    public ElementBuilder transformChildElements(UnaryOperator<ElementBuilder> f) {
        return withChildren(
                children.stream().map(ch ->
                        switch (ch) {
                            case ElementBuilder e -> f.apply(e);
                            default -> ch;
                        }
                ).toList()
        );
    }

    public ElementBuilder transformDescendantOrSelfElements(UnaryOperator<ElementBuilder> f) {
        // Recursion
        ElementBuilder descendantResult =
                transformChildElements(che -> che.transformDescendantOrSelfElements(f));
        return f.apply(descendantResult);
    }

    public ElementBuilder transformDescendantElements(UnaryOperator<ElementBuilder> f) {
        return transformChildElements(che -> che.transformDescendantOrSelfElements(f));
    }

    public ElementBuilder transformSelfElement(UnaryOperator<ElementBuilder> f) {
        return f.apply(this);
    }

    @Override
    public GreenNodes.Element build() {
        return (GreenNodes.Element) CanBeChildBuilder.super.build();
    }

    @Override
    public GreenNodes.Element build(NamespaceScope parentScopeIgnoringDefaultNS) {
        NamespaceScope newScope = parentScopeIgnoringDefaultNS.withoutDefaultNamespace()
                .resolve(this.namespaceScope.inScopeNamespaces());

        // Recursion
        return new GreenNodes.Element(
                name(),
                attributes(),
                newScope,
                childStream()
                        .map(ch -> ch.build(newScope))
                        .map(GreenNodes.Node::asCanBeChild)
                        .toList()
        );
    }

    // Custom element transformations

    /**
     * Returns the "same element", except that there are no prefixed namespace un-declarations
     * (which are not allowed in XML 1.0), and the given parent scope (without its default
     * namespace, if any) is taken as the "starting point". If this element is valid in XML 1.0,
     * then this element and its descendant elements will (functionally) get the extra (non-empty)
     * prefixes in the parent scope that do not conflict with the element's own namespace scope.
     */
    public ElementBuilder withParentScopeIgnoringDefaultNS(NamespaceScope parentScope) {
        NamespaceScope newScope =
                parentScope.withoutDefaultNamespace().resolve(namespaceScope().inScopeNamespaces());

        // The namespace scope additions are completely safe:
        PreconditionUtil.checkArgument(namespaceScope().subScopeOf(newScope));
        PreconditionUtil.checkArgument(namespaceScope().defaultNamespaceOption().equals(newScope.defaultNamespaceOption()));

        // Recursion
        return new ElementBuilder(name(), attributes(), newScope, children())
                .transformChildElements(che -> che.withParentScopeIgnoringDefaultNS(newScope));
    }

    public ElementBuilder removeInterElementWhitespace() {
        // Naive implementation
        boolean hasElementChild = children.stream().anyMatch(NodeBuilder::isElementBuilder);
        boolean hasOnlyInterElementWhitespaceTextChildren = hasElementChild &&
                children.stream().allMatch(ch -> !(ch instanceof TextBuilder(String value)) || value.isBlank());

        List<CanBeChildBuilder> filteredChildren =
                hasOnlyInterElementWhitespaceTextChildren ?
                        children.stream().filter(ch -> !(ch instanceof TextBuilder)).toList() :
                        children;

        return withChildren(
                filteredChildren.stream()
                        .map(ch -> {
                            if (ch instanceof ElementBuilder che) {
                                // Recursion
                                return che.removeInterElementWhitespace();
                            } else {
                                return ch;
                            }
                        })
                        .toList()
        );
    }

    // Factories

    public static ElementBuilder of(GreenNodes.Element element) {
        // Recursive
        return new ElementBuilder(
                element.name(),
                element.attributes(),
                element.namespaceScope(),
                element.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
        );
    }
}
