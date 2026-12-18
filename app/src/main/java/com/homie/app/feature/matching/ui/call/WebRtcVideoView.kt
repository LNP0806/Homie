package com.homie.app.feature.matching.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.homie.app.feature.matching.call.WebRtcEngine
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

/** A video surface of the running call: the local camera ([local] = true, mirrored) or the remote video. */
@Composable
fun WebRtcVideoView(engine: WebRtcEngine, local: Boolean, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceViewRenderer(context).apply {
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setMirror(local)
                setZOrderMediaOverlay(local)
                engine.attachRenderer(local, this)
            }
        },
        onRelease = { view ->
            engine.detachRenderer(local, view)
            view.release()
        }
    )
}
