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

import javax.xml.namespace.QName;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Attribute builder. See {@link NodeBuilder}.
 *
 * @author Chris de Vreeze
 */
public record AttributeBuilder(QName name, String value) implements NodeBuilder {

    public AttributeBuilder {
        Objects.requireNonNull(name);
        Objects.requireNonNull(value);
    }

    @Override
    public Stream<NodeBuilder> childStream() {
        return Stream.empty();
    }

    @Override
    public GreenNodes.Attribute build() {
        return (GreenNodes.Attribute) NodeBuilder.super.build();
    }

    @Override
    public GreenNodes.Attribute build(NamespaceScope parentScopeIgnoringDefaultNS) {
        return new GreenNodes.Attribute(name, value);
    }

    public static AttributeBuilder of(GreenNodes.Attribute attr) {
        return new AttributeBuilder(attr.name(), attr.value());
    }
}
