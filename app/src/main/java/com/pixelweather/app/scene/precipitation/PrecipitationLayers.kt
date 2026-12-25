package com.pixelweather.app.scene.precipitation

import com.pixelweather.app.scene.SceneGeometry
import com.pixelweather.app.scene.SceneLayer

/**
 * Rain, storm and snow slots of the scene. [com.pixelweather.app.scene.SceneRenderer] decides when
 * each one is drawn; what they draw is decided in this folder.
 */
internal class PrecipitationLayers(geometry: SceneGeometry) {
    private val landmarks = Landmarks(geometry)

    /** In front of the clouds and behind the land. */
    val lightning: SceneLayer = LightningLayer(geometry, landmarks)

    /** On the sea, before the rocks and the headland: rings where drops land. */
    val water: SceneLayer = WaterLayer(geometry)

    /** On the headland, the cottage and the lighthouse: settled snow. */
    val cover: SceneLayer = CoverLayer(geometry, landmarks)

    /** In front of the whole scene, dunes included. Must stop at the panel. */
    val falling: SceneLayer = FallingLayer(geometry, landmarks)
}
