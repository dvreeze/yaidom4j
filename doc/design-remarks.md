# Remarks about the design of yaidom4j

Below follow some remarks about my experiences with library design, and about designing/evolving yaidom4j
in particular.

Of course, an understanding of the domain of XML processing (including XML namespaces) is extremely important,
but this document is not about that. This is about software design, in particular library design, and
what I have learned about that over the years.

## Designing yaidom4j

First of all, note that nowadays we are lucky in the sense that keeping much data in-memory is no longer a problem.
Gone are the days when it was unrealistic to keep large XML DOM trees in-memory. Also gone are the days
when immutability of in-memory data led to poor performance due to high object creation costs.

What I learned about library design through my work on yaidom4j and other similar libraries:

* *Modeling the domain* as a software library (in this case XML DOM trees etc.) is a good approach to library development
  * That is, model the domain as *(immutable) data model*, and the code naturally follows from the data model
    * In other words, *specify the domain*, not in natural language, but *as Java code*
    * Many modern Java APIs in the JDK itself exemplify this approach, e.g. FFM and the Class File API
  * That is, concentrate on *what* instead of *how*
  * This is helped a lot by modern *functional programming practices*, including the use of *immutable classes*
  * This is also helped by the *expressiveness* of *modern Java*
    * Java `Stream` pipelines, typically transforming immutable collections into immutable collections
    * Java *records*, typically immutable ones
    * Java *sealed interfaces*
    * Java *pattern matching*
  * This is consistent with *thinking in expressions* rather than *thinking in statements*
  * This is also consistent with the possibility of *mathematically proving correctness* of much of the API
* *Immutability* and *thread-safety* go hand in hand
  * Java records with record components of *immutable types* go a long way (e.g. `String`, `LocalDate` etc.)
  * *Unmodifiable non-view Java collections* created with methods like `List.copyOf` can also offer immutability and thread-safety
  * These immutable collections should be used for collection-valued record components
* *Tree structures* (such as XML DOM trees) can be modeled in a rather straightforward way
  * Nodes can be Java records, and children can be immutable node collections
  * Those immutable collections could be plain Java `List` instances created with method `List.copyOf` etc.
  * Tree node ancestry awareness can be implemented with so-called *red-green trees*
* *Querying of tree structures* (such as XML DOM trees) can in many cases be implemented realistically in a straightforward way
  * Querying of tree nodes along common "XPath-like axes" is in many cases almost trivial to implement
  * This is certainly the case for *depth-first* searches of nodes (satisfying a certain node condition/predicate)
  * For example, the "descendant-or-self" axis is trivially implemented recursively in terms of the "child" axis and the "descendant-or-self" axis itself
  * For trees that are strictly not trees but *graphs* that can have cycles, we need to deal with *directed/undirected cycles*, of course
  * Summarized, there are *simple patterns for implementing tree querying along XPath-like axes* that are widely applicable
* Much *(local) optimization* is possible without compromising the above-mentioned "data modeling approach"
  * One possibility is to offer "strategies" via the `ServiceLoader` architecture
  * When shipping the library with a JPMS module descriptor, used and provided services should be made explicit in the module descriptors
* *JPMS* rocks, in particular when developing Java libraries
  * It makes much sense to provide a *module descriptor* with the library; it should contain a Javadoc comment
  * This is consistent with *thinking in Java packages*, and *encapsulating internal Java packages*
  * Thinking in Java packages also helps *prevent package tangle*
  * Preferably the library has no other dependencies than (part of) the Java JDK, and the module descriptor makes that explicit
  * If the library is used on the module path of an application, "split packages" are prevented by JPMS
  * If the library depends on little more than the `java.base` module, smaller runtimes than a full JDK may be feasible
  * Of course, if the library is used on the module path of an application, "class path hell" is prevented
  * Each "low level" Java library that ships with a (useful) module descriptor helps improve the quality of the Java ecosystem as a whole
    * At the very least, a library without module descriptor should have an "automatic module name" in its MANIFEST file
  * Note that Java Modules and Maven POM files complement each other in describing artifacts
    * JPMS describes the artifact in terms of *Java packages* (exported ones etc.) and *Java Modules* (required ones etc.) 
    * Maven describes the artifact in terms of *GAV coordinates*, which includes the version
* Keep the *conceptual surface area* of the library small and focused
  * Also mind *naming*; the library should really represent the domain that it represents
  * Again, JPMS module descriptors help think about the public API of the library
* Besides regular unit tests, also develop testing code that really takes the library for a "test drive"
  * For example, test the library against very large inputs
  * This is also a form of eating one's own dog food, which helps discover where the *ergonomics* of the library can improve
* On a regular basis, generate *Javadoc* output and study the library from the Javadoc
  * Put enough time into writing good Javadoc comments, including helpful (readable) code snippets
* Write a good *readme* file that makes the reader want to use the library
  * It may refer to the Javadoc; it should contain or link to helpful code snippets
  * The readme should also make clear how the library compares to alternative libraries
* Provide a *package-info* for each Java package
  * It should typically be annotated with "JSpecify" annotation `NullMarked`
  * It should also document the package in a Javadoc comment
* Mind the advice given by Joshua Bloch in his book *Effective Java, 3rd Edition*
  * In particular, leverage *immutability*
  * And *prefer composition to inheritance*
  * Also leverage *Java interfaces* in order to hide implementation details
* In APIs that return `java.util.stream.Stream` instances, follow the `Stream` API in its use of *generics*
  * In particular, do not force the user to deal with *wildcards* in returned `Stream` objects
  * To compensate for the use of *invariant* return types, consider offering easy-to-use upcasting/downcasting methods for better ergonomics
  * `Stream` factories taking `Function` or `Predicate` parameters should follow the `Stream` API w.r.t. *covariance and contravariance*
* *Consistency* and a *clear philosophy* of the library are important
  * It cannot be all things to all users, and that is quite ok
  * The library is a reflection of what the designer/designers think is important
  * It is also ok if the library is somewhat *low level*, especially if it enables syntactic sugar or even higher level APIs on top of it
  * In the case of yaidom4j, `ElementBuilder` factories for a specific XML dialect can make `ElementBuilder` creation more friendly
  * Moreover, in the case of yaidom4j, XML-dialect-specific wrappers around `Element` can offer a more *type-safe query experience* (compared to plain `ElementApi`)
  * Furthermore, rudimentary *XML templating* in yaidom4j could be based on the combination of parsed XML strings and `ElementBuilder` instances filling in details
  * Finally, limited *XPath* support can be implemented on top of yaidom4j, backed by the yaidom4j *query API*
