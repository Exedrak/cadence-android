package dev.exedrak.cadence.core.domain.update

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class AppVersionTest {
    @Test
    fun `tags, plain versions and build names all parse`() {
        assertThat(AppVersion.parse("v0.2.0")).isEqualTo(AppVersion(0, 2, 0))
        assertThat(AppVersion.parse("1.10.3")).isEqualTo(AppVersion(1, 10, 3))
        assertThat(AppVersion.parse("0.2.0-debug")).isEqualTo(AppVersion(0, 2, 0))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "0.2", "v", "0.2.0.1", "one.two.three", "0.-1.0", "latest"])
    fun `anything else is not a version`(text: String) {
        assertThat(AppVersion.parse(text)).isNull()
    }

    @Test
    fun `versions compare numerically, not as text`() {
        assertThat(AppVersion(0, 10, 0)).isGreaterThan(AppVersion(0, 9, 9))
        assertThat(AppVersion(1, 0, 0)).isGreaterThan(AppVersion(0, 99, 99))
        assertThat(AppVersion(0, 2, 1)).isGreaterThan(AppVersion(0, 2, 0))
        assertThat(AppVersion(0, 2, 0).toString()).isEqualTo("0.2.0")
    }
}
