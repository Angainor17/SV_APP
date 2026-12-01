package su.sv.commonui.ui.linkify

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/**
 * Created by: androdev
 * Date: 03-11-2024
 * Time: 2:59 PM
 * Email: Kjuraev.001@mail.ru
 */

@Composable
@ExperimentalTextApi
fun LinkifyText(
    content: LinkifyContent,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    onUrlClicked: ((String) -> Unit)? = null
) {
    // LinkAnnotation.Url открывает ссылку через LocalUriHandler — подменяем его, чтобы клик
    // уходил в onUrlClicked, а без обработчика ссылки оставались неактивными.
    val uriHandler = remember(onUrlClicked) {
        object : UriHandler {
            override fun openUri(uri: String) {
                if (uri.isNotBlank()) onUrlClicked?.invoke(uri)
            }
        }
    }
    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        BasicText(
            text = content.getAnnotatedString(),
            modifier = modifier,
            style = style,
            softWrap = softWrap,
            overflow = overflow,
            maxLines = maxLines,
            onTextLayout = onTextLayout,
        )
    }
}
