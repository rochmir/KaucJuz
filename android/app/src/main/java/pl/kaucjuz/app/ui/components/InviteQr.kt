package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.screens.voucher.BarcodeGenerator
import pl.kaucjuz.app.ui.screens.voucher.BarcodeResult
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato

/**
 * Kod QR z adresem zaproszenia, zawsze na białym tle z marginesem (także w trybie ciemnym).
 */
@Composable
fun InviteQrCode(
    url: String,
    modifier: Modifier = Modifier,
    size: Dp = 176.dp,
) {
    val qrState by produceState<BarcodeResult>(initialValue = BarcodeResult.Loading, key1 = url) {
        value = BarcodeGenerator.generate(
            code = url,
            format = BarcodeFormat.QR_CODE,
            width = 512,
            height = 512,
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (val res = qrState) {
            is BarcodeResult.Loading -> {
                Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = Color(0xFF16D67A),
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            is BarcodeResult.Success -> {
                Image(
                    bitmap = res.bitmap,
                    contentDescription = stringResource(R.string.invites05_qr_cd),
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(size),
                )
            }
            is BarcodeResult.Empty,
            is BarcodeResult.Error -> {
                Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
                    Text(
                        text = (res as? BarcodeResult.Error)?.message.orEmpty(),
                        color = Color(0xFFC4202B),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/**
 * Trzy sposoby zaproszenia razem w jednym miejscu:
 * 1) kod QR z linkiem (białe tło z marginesem),
 * 2) duży krótki kod z przyciskiem kopiowania,
 * 3) pełny link z przyciskami kopiowania i udostępniania.
 */
@Composable
fun InviteMethodsPanel(
    code: String,
    url: String,
    onCopyCode: () -> Unit,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    infoText: String? = null,
) {
    val c = KaucTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!infoText.isNullOrBlank()) {
            Text(
                text = infoText,
                color = c.pom,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
        }

        InviteQrCode(url = url)

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.invites05_short_code_label),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = code,
            color = c.tusz,
            fontFamily = Lato,
            fontWeight = FontWeight.Black,
            fontSize = 34.sp,
            letterSpacing = 5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        GradientButton(
            text = stringResource(R.string.invites05_copy_code),
            onClick = onCopyCode,
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Soft,
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.invites05_link_label),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = url,
            color = c.zielenTekst,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GradientButton(
                text = stringResource(R.string.invites05_copy_link),
                onClick = onCopyLink,
                modifier = Modifier.weight(1f),
                variant = ButtonVariant.Soft,
            )
            GradientButton(
                text = stringResource(R.string.invites05_share),
                onClick = onShare,
                modifier = Modifier.weight(1f),
                variant = ButtonVariant.Primary,
            )
        }
    }
}
