package {{packageName}}

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeViewModelTest {
    @Test
    fun incrementAndReset() {
        val vm = HomeViewModel()
        vm.onEvent(HomeEvent.Increment)
        vm.onEvent(HomeEvent.Increment)
        assertEquals(2, vm.state.value.count)
        vm.onEvent(HomeEvent.Reset)
        assertEquals(0, vm.state.value.count)
    }

    @Test
    fun greetingContainsPlatform() {
        assertTrue(Greeting().greet().startsWith("Hello, "))
    }
}
