/**
 * Modul: :code-plugins:flutter-generators
 *
 * Datei-Vorlagen für Bloc, Cubit, Riverpod und ein Feature-Gerüst – reine Logik (TemplatesTest).
 */
package com.codeforge.plugin.fluttergen

/** Art des Generators. */
enum class GenKind(val label: String) {
    BLOC("Bloc"),
    CUBIT("Cubit"),
    NOTIFIER("Riverpod Notifier"),
    ASYNC_NOTIFIER("Riverpod AsyncNotifier"),
    PROVIDER("Riverpod Provider"),
    FEATURE("Feature-Gerüst"),
}

/** Optionen. */
data class GenOptions(val kind: GenKind, val name: String, val folder: String, val equatable: Boolean = true, val codegen: Boolean = false)

/** Zu schreibende Datei (Pfad relativ zur Projektwurzel). */
data class GenFile(val path: String, val content: String)

object Templates {
    private val WORD = Regex("[A-Za-z0-9]+")

    /** `user profile` / `userProfile` / `user_profile` → `UserProfile`. */
    fun pascal(name: String): String = words(name).joinToString("") { w -> w.replaceFirstChar { it.uppercaseChar() } }

    /** → `userProfile`. */
    fun camel(name: String): String = pascal(name).replaceFirstChar { it.lowercaseChar() }

    /** → `user_profile`. */
    fun snake(name: String): String = words(name).joinToString("_") { it.lowercase() }

    private fun words(name: String): List<String> =
        WORD.findAll(name.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")).map { it.value }.toList()

    /** Gültiger Dart-Name (beginnt mit Buchstabe, keine Schlüsselwörter). */
    fun valid(name: String): Boolean {
        val s = snake(name)
        return s.isNotEmpty() && s.first().isLetter() && s !in setOf("class", "enum", "extends", "new", "this", "super", "void", "null")
    }

    /** Standardordner je Art. */
    fun defaultFolder(kind: GenKind, name: String): String = when (kind) {
        GenKind.BLOC -> "lib/blocs/${snake(name)}"
        GenKind.CUBIT -> "lib/cubits/${snake(name)}"
        GenKind.NOTIFIER, GenKind.ASYNC_NOTIFIER, GenKind.PROVIDER -> "lib/providers"
        GenKind.FEATURE -> "lib/features/${snake(name)}"
    }

    /** Dateien für [o]. */
    fun files(o: GenOptions): List<GenFile> {
        val dir = o.folder.trim().trim('/').ifEmpty { defaultFolder(o.kind, o.name) }
        val p = pascal(o.name)
        val s = snake(o.name)
        return when (o.kind) {
            GenKind.BLOC -> bloc(dir, p, s, o.equatable)
            GenKind.CUBIT -> cubit(dir, p, s, o.equatable)
            GenKind.NOTIFIER -> listOf(GenFile("$dir/${s}_provider.dart", notifier(p, s, async = false, o.codegen)))
            GenKind.ASYNC_NOTIFIER -> listOf(GenFile("$dir/${s}_provider.dart", notifier(p, s, async = true, o.codegen)))
            GenKind.PROVIDER -> listOf(GenFile("$dir/${s}_provider.dart", provider(p, s, o.codegen)))
            GenKind.FEATURE -> feature(dir, p, s)
        }
    }

    private fun bloc(dir: String, p: String, s: String, equatable: Boolean): List<GenFile> {
        val eq = if (equatable) "import 'package:equatable/equatable.dart';\n" else ""
        val bloc = """
            |import 'package:flutter_bloc/flutter_bloc.dart';
            |${eq}
            |part '${s}_event.dart';
            |part '${s}_state.dart';
            |
            |class ${p}Bloc extends Bloc<${p}Event, ${p}State> {
            |  ${p}Bloc() : super(const ${p}Initial()) {
            |    on<${p}Started>((event, emit) async {
            |      emit(const ${p}Loading());
            |      // TODO: Daten laden
            |      emit(const ${p}Loaded());
            |    });
            |  }
            |}
            |""".trimMargin().replace("\n\n\npart", "\n\npart")
        val base = if (equatable) " extends Equatable" else ""
        val props = if (equatable) "\n\n  @override\n  List<Object?> get props => [];" else ""
        val event = """
            |part of '${s}_bloc.dart';
            |
            |sealed class ${p}Event$base {
            |  const ${p}Event();$props
            |}
            |
            |final class ${p}Started extends ${p}Event {
            |  const ${p}Started();
            |}
            |""".trimMargin()
        val state = """
            |part of '${s}_bloc.dart';
            |
            |sealed class ${p}State$base {
            |  const ${p}State();$props
            |}
            |
            |final class ${p}Initial extends ${p}State {
            |  const ${p}Initial();
            |}
            |
            |final class ${p}Loading extends ${p}State {
            |  const ${p}Loading();
            |}
            |
            |final class ${p}Loaded extends ${p}State {
            |  const ${p}Loaded();
            |}
            |
            |final class ${p}Failure extends ${p}State {
            |  const ${p}Failure(this.message);
            |
            |  final String message;${if (equatable) "\n\n  @override\n  List<Object?> get props => [message];" else ""}
            |}
            |""".trimMargin()
        return listOf(GenFile("$dir/${s}_bloc.dart", bloc), GenFile("$dir/${s}_event.dart", event), GenFile("$dir/${s}_state.dart", state))
    }

    private fun cubit(dir: String, p: String, s: String, equatable: Boolean): List<GenFile> {
        val eq = if (equatable) "import 'package:equatable/equatable.dart';\n" else ""
        val cubit = """
            |import 'package:flutter_bloc/flutter_bloc.dart';
            |$eq
            |part '${s}_state.dart';
            |
            |class ${p}Cubit extends Cubit<${p}State> {
            |  ${p}Cubit() : super(const ${p}State());
            |
            |  void load() {
            |    emit(state.copyWith(loading: true));
            |    // TODO: Daten laden
            |    emit(state.copyWith(loading: false));
            |  }
            |}
            |""".trimMargin().replace("\n\n\npart", "\n\npart")
        val state = """
            |part of '${s}_cubit.dart';
            |
            |final class ${p}State${if (equatable) " extends Equatable" else ""} {
            |  const ${p}State({this.loading = false, this.error});
            |
            |  final bool loading;
            |  final String? error;
            |
            |  ${p}State copyWith({bool? loading, String? error}) =>
            |      ${p}State(loading: loading ?? this.loading, error: error ?? this.error);${if (equatable) "\n\n  @override\n  List<Object?> get props => [loading, error];" else ""}
            |}
            |""".trimMargin()
        return listOf(GenFile("$dir/${s}_cubit.dart", cubit), GenFile("$dir/${s}_state.dart", state))
    }

    private fun notifier(p: String, s: String, async: Boolean, codegen: Boolean): String = when {
        codegen && async -> """
            |import 'package:riverpod_annotation/riverpod_annotation.dart';
            |
            |part '${s}_provider.g.dart';
            |
            |@riverpod
            |class $p extends _$$p {
            |  @override
            |  Future<List<String>> build() async {
            |    // TODO: Daten laden
            |    return [];
            |  }
            |}
            |""".trimMargin()
        codegen -> """
            |import 'package:riverpod_annotation/riverpod_annotation.dart';
            |
            |part '${s}_provider.g.dart';
            |
            |@riverpod
            |class $p extends _$$p {
            |  @override
            |  int build() => 0;
            |
            |  void increment() => state++;
            |}
            |""".trimMargin()
        async -> """
            |import 'package:flutter_riverpod/flutter_riverpod.dart';
            |
            |final ${camel(p)}Provider = AsyncNotifierProvider<${p}Notifier, List<String>>(${p}Notifier.new);
            |
            |class ${p}Notifier extends AsyncNotifier<List<String>> {
            |  @override
            |  Future<List<String>> build() async {
            |    // TODO: Daten laden
            |    return [];
            |  }
            |
            |  Future<void> refresh() async {
            |    state = const AsyncLoading();
            |    state = await AsyncValue.guard(build);
            |  }
            |}
            |""".trimMargin()
        else -> """
            |import 'package:flutter_riverpod/flutter_riverpod.dart';
            |
            |final ${camel(p)}Provider = NotifierProvider<${p}Notifier, int>(${p}Notifier.new);
            |
            |class ${p}Notifier extends Notifier<int> {
            |  @override
            |  int build() => 0;
            |
            |  void increment() => state++;
            |}
            |""".trimMargin()
    }

    private fun provider(p: String, s: String, codegen: Boolean): String = if (codegen) {
        """
            |import 'package:riverpod_annotation/riverpod_annotation.dart';
            |
            |part '${s}_provider.g.dart';
            |
            |@riverpod
            |String ${camel(p)}(Ref ref) => '$p';
            |""".trimMargin()
    } else {
        """
            |import 'package:flutter_riverpod/flutter_riverpod.dart';
            |
            |final ${camel(p)}Provider = Provider<String>((ref) => '$p');
            |""".trimMargin()
    }

    private fun feature(dir: String, p: String, s: String): List<GenFile> = listOf(
        GenFile("$dir/domain/${s}.dart", "class $p {\n  const $p({required this.id});\n\n  final String id;\n}\n"),
        GenFile(
            "$dir/domain/${s}_repository.dart",
            "import '${s}.dart';\n\nabstract interface class ${p}Repository {\n  Future<List<$p>> load();\n}\n",
        ),
        GenFile(
            "$dir/data/${s}_repository_impl.dart",
            "import '../domain/${s}.dart';\nimport '../domain/${s}_repository.dart';\n\n" +
                "class ${p}RepositoryImpl implements ${p}Repository {\n  @override\n  Future<List<$p>> load() async => const [];\n}\n",
        ),
        GenFile(
            "$dir/presentation/${s}_page.dart",
            "import 'package:flutter/material.dart';\n\nclass ${p}Page extends StatelessWidget {\n  const ${p}Page({super.key});\n\n" +
                "  @override\n  Widget build(BuildContext context) {\n    return Scaffold(\n      appBar: AppBar(title: const Text('$p')),\n" +
                "      body: const Center(child: Text('$p')),\n    );\n  }\n}\n",
        ),
    )

    /** Benötigte Pakete (für den Hinweis). */
    fun packages(o: GenOptions): List<String> = when (o.kind) {
        GenKind.BLOC, GenKind.CUBIT -> listOfNotNull("flutter_bloc", "equatable".takeIf { o.equatable })
        GenKind.NOTIFIER, GenKind.ASYNC_NOTIFIER, GenKind.PROVIDER ->
            if (o.codegen) listOf("flutter_riverpod", "riverpod_annotation", "riverpod_generator (dev)", "build_runner (dev)") else listOf("flutter_riverpod")
        GenKind.FEATURE -> emptyList()
    }
}
