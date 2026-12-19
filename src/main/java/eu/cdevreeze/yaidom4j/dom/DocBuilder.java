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

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Document builder. See {@link NodeBuilder}.
 *
 * @author Chris de Vreeze
 */
public record DocBuilder(Optional<URI> uriOption,
                         List<CanBeChildBuilder> children) implements NodeBuilder {

    public DocBuilder {
        children = List.copyOf(children);

        Objects.requireNonNull(uriOption);

        PreconditionUtil.checkArgument(
                children.stream().filter(NodeBuilder::isElementBuilder).count() == 1
        );
    }

    @Override
    public Stream<NodeBuilder> childStream() {
        return children.stream().map(n -> n);
    }

    public DocBuilder withUri(URI uri) {
        return new DocBuilder(Optional.of(uri), children);
    }

    public ElementBuilder documentElement() {
        return childStream().filter(NodeBuilder::isElementBuilder)
                .map(NodeBuilder::asElementBuilder)
                .findFirst()
                .orElseThrow();
    }

    /**
     * Removes all inter-element whitespace, through the equally named method on the document element.
     */
    public DocBuilder removeInterElementWhitespace() {
        return new DocBuilder(
                uriOption(),
                children().stream()
                        .map(ch -> {
                            if (ch instanceof ElementBuilder e) {
                                return e.removeInterElementWhitespace();
                            } else {
                                return ch;
                            }
                        })
                        .toList()
        );
    }

    @Override
    public GreenNodes.Document build() {
        return (GreenNodes.Document) NodeBuilder.super.build();
    }

    @Override
    public GreenNodes.Document build(NamespaceScope parentScopeIgnoringDefaultNS) {
        return new GreenNodes.Document(
                uriOption,
                children.stream()
                        .map(ch -> ch.build(parentScopeIgnoringDefaultNS).asCanBeChild())
                        .toList()
        );
    }

    public static DocBuilder of(ElementBuilder element) {
        return new DocBuilder(Optional.empty(), List.of(element));
    }

    public static DocBuilder of(GreenNodes.Document doc) {
        return new DocBuilder(
                doc.uriOption(),
                doc.childStream().map(NodeBuilder::of).map(NodeBuilder::asCanBeChildBuilder).toList()
        );
    }
}
