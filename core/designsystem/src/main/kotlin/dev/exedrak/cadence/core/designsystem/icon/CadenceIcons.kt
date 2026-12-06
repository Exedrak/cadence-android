package dev.exedrak.cadence.core.designsystem.icon

import androidx.annotation.DrawableRes
import dev.exedrak.cadence.core.designsystem.R

/**
 * Icons used across the app, bundled as vector drawables so the app does not depend on the large (and frozen)
 * Material icons artifact.
 */
object CadenceIcons {
    @DrawableRes val Add: Int = R.drawable.ic_add

    @DrawableRes val Close: Int = R.drawable.ic_close

    @DrawableRes val Delete: Int = R.drawable.ic_delete

    @DrawableRes val Remove: Int = R.drawable.ic_remove
}
