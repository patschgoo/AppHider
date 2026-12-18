package com.patschgoo.apphider.ui

import android.content.Context
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object IconCache {
    private val cache = LruCache<String, ImageBitmap>(400)

    fun get(pkg: String): ImageBitmap? = cache.get(pkg)

    fun load(context: Context, pkg: String): ImageBitmap? = runCatching {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val info = pm.getApplicationInfo(pkg, PackageManager.MATCH_DISABLED_COMPONENTS)
        info.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
    }.getOrNull()?.also { cache.put(pkg, it) }
}

@Composable
fun AppIcon(packageName: String, dimmed: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon by produceState(initialValue = IconCache.get(packageName), packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { IconCache.load(context, packageName) }
        }
    }
    val sized = modifier
        .size(40.dp)
        .alpha(if (dimmed) 0.4f else 1f)
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = sized)
    } else {
        Box(
            sized.background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(10.dp),
            )
        )
    }
}
