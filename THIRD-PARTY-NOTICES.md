# Third-party notices

EVM Tracker includes the open source libraries below. All of them are free of charge, for commercial use too. None of their
licenses requires this app's own source code to be published. The full license and notice texts are in the
[licenses](licenses) folder. This file and that folder are also inside the app jar and in the Windows app folder.

## Libraries inside the app

| Library | Version | Copyright | License | Texts |
| --- | --- | --- | --- | --- |
| Apache POI (`poi`, `poi-ooxml`, `poi-ooxml-lite`) | 5.5.1 | 2003-2025 The Apache Software Foundation | Apache-2.0 | [poi](licenses/poi) |
| Apache XMLBeans | 5.3.0 | The Apache Software Foundation | Apache-2.0 | [xmlbeans](licenses/xmlbeans) |
| Apache Commons Codec | 1.20.0 | 2002-2025 The Apache Software Foundation | Apache-2.0 | [commons-codec](licenses/commons-codec) |
| Apache Commons Collections | 4.5.0 | 2001-2025 The Apache Software Foundation | Apache-2.0 | [commons-collections4](licenses/commons-collections4) |
| Apache Commons Compress | 1.28.0 | 2002-2025 The Apache Software Foundation | Apache-2.0 | [commons-compress](licenses/commons-compress) |
| Apache Commons IO | 2.21.0 | 2002-2025 The Apache Software Foundation | Apache-2.0 | [commons-io](licenses/commons-io) |
| Apache Commons Lang | 3.18.0 | 2001-2025 The Apache Software Foundation | Apache-2.0 | [commons-lang3](licenses/commons-lang3) |
| Apache Commons Math | 3.6.1 | 2001-2016 The Apache Software Foundation | Apache-2.0 | [commons-math3](licenses/commons-math3) |
| Apache Log4j API | 2.25.6 | 1999-2026 The Apache Software Foundation | Apache-2.0 | [log4j-api](licenses/log4j-api) |
| Apache Log4j Core | 2.25.6 | 1999-2012 Apache Software Foundation | Apache-2.0 | [log4j-core](licenses/log4j-core) |
| SparseBitSet | 1.3 | Paladin Software International, Incorporated | Apache-2.0 | [sparsebitset](licenses/sparsebitset) |
| curvesapi | 1.08 | 2005 Graph Builder | BSD-3-Clause | [curvesapi](licenses/curvesapi) |
| JFreeChart | 1.5.6 | 2000-present David Gilbert and Contributors | LGPL-2.1-or-later | [jfreechart](licenses/jfreechart) |

Some of the Apache libraries contain small parts under other permissive licenses (MIT, BSD and similar). Those terms are in
the library's own `LICENSE.txt`.

## JFreeChart (LGPL)

This app uses JFreeChart to draw charts. JFreeChart and its use are covered by the GNU Lesser General Public License,
version 2.1 or later. It is included unmodified, as published on Maven Central. Its source code is at
<https://repo1.maven.org/maven2/org/jfree/jfreechart/1.5.6/jfreechart-1.5.6-sources.jar>.

To use a changed version of JFreeChart, set its version in `pom.xml` and rebuild with `mvn package`.

## Java runtime (Windows app only)

The Windows app folder also holds a cut-down Java runtime, taken from the JDK that built it. OpenJDK builds such as Eclipse
Temurin are licensed under GPL-2.0 with the Classpath Exception, which lets an app run on them without taking on the GPL.
The runtime's license texts are in its `legal` folder and must stay there. The plain jar holds no Java runtime.

## Giving the app to anyone outside the company

Contractors working off-site and customers count as outside. Along with the app:

1. Keep this file, the `licenses` folder and the runtime's `legal` folder with it.
2. For JFreeChart, include `jfreechart-1.5.6-sources.jar` (link above) and this app's source or object code, so the
   recipient can rebuild the app with a changed JFreeChart. Don't forbid them from modifying the app for their own use, or
   from reverse engineering it to debug such changes.
3. For the Windows app, provide the source code of the bundled OpenJDK version too.

## Export classification

The Apache Software Foundation lists Apache POI and Commons Compress under ECCN 5D002, because they can work with encrypted
files ([ASF export page](https://www.apache.org/licenses/exports/)). Check with whoever handles export control before
sending the app outside the United States.

## Not shipped

JUnit (EPL-1.0) and Hamcrest (BSD), used for tests, and the Maven plugins, used for building, are not in the app.

## Keeping this up to date

When a library in `pom.xml` is added, removed or updated, update the table and copy the `LICENSE` and `NOTICE` texts from
the new jar's `META-INF` into `licenses`. `target/evm-tracker-sbom.json` lists what the build really includes.
