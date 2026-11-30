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

package eu.cdevreeze.yaidom4j.annotation;

import java.lang.annotation.*;

/**
 * Annotation declaring (deep) immutability of the annotated class (or interface).
 * <p>
 * The notion of immutability follows Joshua Bloch's definition in his book Effective Java, 3rd Edition.
 * <p>
 * That is, an immutable class cannot be extended (typically by making it final), and contains only
 * private final instance fields, whose (immutable) state is established by the constructor. The declared
 * types of those private final instance fields are either immutable themselves, or deep copies are used
 * in constructor(s) and methods that expose that "internal instance state" (typically "getters").
 * <p>
 * JDK classes are immutable and thread-safe if the documentation says so. For example,
 * {@link String}, {@link java.time.Instant} and {@link javax.xml.namespace.QName}) are immutable classes.
 * Clearly, legacy classes such as {@link java.util.Date} and {@link java.util.Calendar} are NOT immutable.
 * <p>
 * Java Collection-valued instance fields must be initialized using methods such as
 * {@link java.util.List#copyOf}, {@link java.util.Set#copyOf} and {@link java.util.Map#copyOf}, thus
 * effectively making those collections (of immutable elements) immutable collections.
 * <p>
 * Note that it is rather easy to make Java records immutable, especially if all record components
 * are declared to be of an immutable type.
 * <p>
 * If the annotation is used on an interface or on a class with subclasses, then all subtypes of those
 * interfaces or classes must be immutable.
 * <p>
 * Immutable classes are also thread-safe.
 *
 * @author Chris de Vreeze
 */
@Target(ElementType.TYPE)
@Inherited
@Retention(RetentionPolicy.RUNTIME)
public @interface Immutable {
}
