package com.codeforge.plugin.fluttergen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplatesTest {
    @Test
    fun names() {
        assertEquals("UserProfile", Templates.pascal("user profile"))
        assertEquals("UserProfile", Templates.pascal("userProfile"))
        assertEquals("user_profile", Templates.snake("UserProfile"))
        assertEquals("userProfile", Templates.camel("user_profile"))
        assertFalse(Templates.valid("1abc") || Templates.valid("") || Templates.valid("class"))
    }

    @Test
    fun blocFiles() {
        val files = Templates.files(GenOptions(GenKind.BLOC, "login", ""))
        assertEquals(listOf("lib/blocs/login/login_bloc.dart", "lib/blocs/login/login_event.dart", "lib/blocs/login/login_state.dart"), files.map { it.path })
        assertTrue(files[0].content.contains("class LoginBloc extends Bloc<LoginEvent, LoginState>"))
        assertTrue(files[2].content.contains("sealed class LoginState extends Equatable"))
        assertFalse(files[0].content.contains("\n\n\n"))
        val plain = Templates.files(GenOptions(GenKind.CUBIT, "cart", "lib/x/", equatable = false))
        assertEquals("lib/x/cart_cubit.dart", plain[0].path)
        assertFalse(plain[1].content.contains("Equatable") || plain[0].content.contains("\n\n\n"))
    }

    @Test
    fun riverpodVariants() {
        val gen = Templates.files(GenOptions(GenKind.NOTIFIER, "counter", "", codegen = true)).single()
        assertTrue(gen.content, gen.content.contains("class Counter extends _\$Counter") && gen.content.contains("part 'counter_provider.g.dart';"))
        val async = Templates.files(GenOptions(GenKind.ASYNC_NOTIFIER, "todos", "")).single().content
        assertTrue(async.contains("AsyncNotifierProvider<TodosNotifier, List<String>>(TodosNotifier.new)"))
        assertEquals(4, Templates.files(GenOptions(GenKind.FEATURE, "shop", "")).size)
        assertEquals(listOf("flutter_riverpod", "riverpod_annotation", "riverpod_generator (dev)", "build_runner (dev)"),
            Templates.packages(GenOptions(GenKind.PROVIDER, "x", "", codegen = true)))
    }
}
