// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.processing;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

/**
 * Writes {@code META-INF/modcron/node-types}: one class name per line, for every class annotated
 * {@code @NodeType} or {@code @ServiceType}, and for every class or package labelling a palette
 * category with {@code @NodeCategory} (a package as {@code its.name.package-info}). The engine
 * reads it to find the node types in a plugin jar.
 *
 * <p>On Java 23 and newer, annotation processors on the class path no longer run by default: add
 * {@code <proc>full</proc>} to the compiler configuration, or list {@code modcron-node-api} under
 * {@code annotationProcessorPaths}.
 */
@SupportedAnnotationTypes({
  "com.modcron.node.NodeType",
  "com.modcron.node.ServiceType",
  "com.modcron.node.NodeCategory",
  "com.modcron.node.NodeCategories"
})
public final class NodeTypeIndexProcessor extends AbstractProcessor {

  /** Where the index is written inside a plugin jar. */
  public static final String INDEX = "META-INF/modcron/node-types";

  /**
   * Where the Node API version the plugin was compiled against is written inside a plugin jar
   * (one line, such as {@code 0.4.0}): the version of the Node API jar this processor came from.
   * A server reads it, not a number typed in the plugin's build, to decide whether it can run the
   * plugin.
   */
  public static final String BUILT_FOR = "META-INF/modcron/node-api-version";

  private final Set<String> classNames = new TreeSet<>();

  @Override
  public SourceVersion getSupportedSourceVersion() {
    return SourceVersion.latestSupported();
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
    for (TypeElement annotation : annotations) {
      for (Element e : round.getElementsAnnotatedWith(annotation)) {
        boolean category = annotation.getSimpleName().toString().startsWith("NodeCategor");
        if (category && e.getKind() == ElementKind.PACKAGE) {
          classNames.add(((PackageElement) e).getQualifiedName() + ".package-info");
        } else if (category && (e.getKind().isClass() || e.getKind().isInterface())) {
          classNames.add(processingEnv.getElementUtils().getBinaryName((TypeElement) e).toString());
        } else if (e.getKind() == ElementKind.CLASS || e.getKind() == ElementKind.RECORD) {
          classNames.add(processingEnv.getElementUtils().getBinaryName((TypeElement) e).toString());
        } else {
          processingEnv
              .getMessager()
              .printMessage(
                  Diagnostic.Kind.ERROR,
                  "@NodeType and @ServiceType belong on a class or record",
                  e);
        }
      }
    }
    if (round.processingOver() && !classNames.isEmpty()) {
      try {
        FileObject file =
            processingEnv.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "", INDEX);
        try (Writer w = file.openWriter()) {
          for (String name : classNames) {
            w.write(name);
            w.write('\n');
          }
        }
      } catch (IOException ex) {
        processingEnv
            .getMessager()
            .printMessage(Diagnostic.Kind.ERROR, "Cannot write " + INDEX + ": " + ex.getMessage());
      }
      try {
        FileObject file =
            processingEnv.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "", BUILT_FOR);
        try (Writer w = file.openWriter()) {
          w.write(nodeApiVersion());
          w.write('\n');
        }
      } catch (IOException | IllegalStateException ex) {
        processingEnv
            .getMessager()
            .printMessage(
                Diagnostic.Kind.ERROR, "Cannot write " + BUILT_FOR + ": " + ex.getMessage());
      }
    }
    return false;
  }

  /** The version of the Node API jar this processor is part of. */
  static String nodeApiVersion() throws IOException {
    java.util.Properties p = new java.util.Properties();
    try (java.io.InputStream in =
        NodeTypeIndexProcessor.class.getResourceAsStream("/META-INF/modcron/node-api.properties")) {
      if (in == null)
        throw new IllegalStateException("the Node API jar has no META-INF/modcron/node-api.properties");
      p.load(in);
    }
    String v = p.getProperty("version", "").strip();
    if (v.isEmpty() || v.startsWith("${"))
      throw new IllegalStateException("the Node API jar does not say its version");
    return v;
  }

  /** The charset of the index file. */
  public static java.nio.charset.Charset charset() {
    return StandardCharsets.UTF_8;
  }
}
