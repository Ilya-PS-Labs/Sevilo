package com.wuvilo.features.customization

import com.wuvilo.core.model.HomeCustomization
import com.wuvilo.core.model.LayoutTransform

object HomeLayoutResetter {
    fun resetPositions(home: HomeCustomization): HomeCustomization = home.copy(
        logoTransform = LayoutTransform(),
        clockTransform = LayoutTransform(),
        dateTransform = LayoutTransform(),
        greetingTransform = LayoutTransform(),
    )
}
