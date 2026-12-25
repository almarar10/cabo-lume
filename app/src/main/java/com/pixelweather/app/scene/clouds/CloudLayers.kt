package com.pixelweather.app.scene.clouds

import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer

/**
 * Cloud and fog slots of the scene. [com.pixelweather.app.scene.SceneRenderer] decides when each
 * one is drawn; what they draw is decided in this folder.
 */
internal class CloudLayers(geometry: SceneGeometry) {
    /** Next to the sun or the moon: behind the moon, in front of the sun. */
    val fair: SceneLayer = FairCloudLayer(geometry)

    /** Over the whole sky, sun and stars included, and behind the land. */
    val overcast: SceneLayer = OvercastLayer(geometry)

    /** Over the far land, the sea and the rocks, and behind the headland. */
    val farFog: SceneLayer = FarFogLayer(geometry)

    /** Over everything but the dark dunes at the front. */
    val nearFog: SceneLayer = NearFogLayer(geometry)
}
