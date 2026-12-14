package com.moaz.cashier.ui.components

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moaz.cashier.data.Sale
import com.moaz.cashier.data.SaleItem
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.money.SaleCalculator
import com.moaz.cashier.ui.AppLanguage
import com.moaz.cashier.ui.theme.MoneyLargeStyle
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzElevation
import com.moaz.cashier.ui.theme.MzGradients
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.util.InvoiceFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Premium designed invoice (v1.10.2): the on-screen face of a sale,
 * shared by the POS success dialog and the sales-history detail sheet.
 *
 * Layout follows the owner's liked sample, in MZ blues: a large dark
 * header band with the big white «فاتورة» title opposite the shop
 * logo/name, a «فاتورة إلى:» customer block with a dashed underline
 * opposite the invoice #id and date, numbered item rows (NO. + name +
 * qty × price + total) with row separators, the totals block (no tax),
 * a centered thank-you line, and a dark footer band carrying the shop
 * phone and CASHIER by MZ.
 *
 * The body sits on the theme surface (white in light mode, the dark
 * card tone in dark mode) so every amount stays readable in both
 * themes. All amounts are minor units; labels go through tr()/trf()
 * so the card mirrors with the app language (Arabic RTL / English
 * LTR). The plain-text twin for copy/share/print stays in
 * InvoiceFormatter.
 */
@Composable
fun InvoiceCard(
    shopName: String,
    phone: String,
    logoPath: String?,
    currency: CurrencyInfo,
    sale: Sale,
    items: List<SaleItem>,
    customerName: String?,
    customerPointsBalance: Long? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MzRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = MzElevation.raised,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            InvoiceHeader(shopName = shopName, phone = phone, logoPath = logoPath)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                BillToBlock(sale = sale, customerName = customerName)
                Spacer(modifier = Modifier.height(12.dp))
                InvoiceMetaChips(sale = sale)
                Spacer(modifier = Modifier.height(16.dp))
                ItemsHeader()
                if (items.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = tr("لا توجد أصناف مسجلة في هذه الفاتورة."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    items.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme
                                    .outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                        InvoiceItemRow(
                            index = index,
                            item = item,
                            currency = currency
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                DashedDivider()
                Spacer(modifier = Modifier.height(10.dp))
                InvoiceTotals(
                    sale = sale,
                    currency = currency,
                    customerPointsBalance = customerPointsBalance
                )
                Spacer(modifier = Modifier.height(16.dp))
                // «مع خالص الشكر» has no Translations entry yet, so
                // this uses the existing thank-you key (see report).
                Text(
                    text = tr("مع خالص الشكر"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = readableSemanticColor(MzColors.Primary),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            // Terms & instructions in small text at the bottom of
            // the invoice, directly above the footer band (owner
            // note). Header/footer bands span the full card width
            // edge-to-edge; only this strip keeps inner padding.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                        .copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr("القواعد والتعليمات:") + " " + tr(
                        "لا يمكن استرجاع أو استبدال البضائع بعد مرور 14 يوماً من تاريخ الشراء إلا في حالة وجود عيب مصنعي. يجب إحضار الفاتورة الأصلية عند الاسترجاع أو الاستبدال."
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            InvoiceFooter(phone = phone)
        }
    }
}

/**
 * Large dark MZ band: shop logo/name on the start side, the big
 * white «فاتورة» title on the opposite side, cyan accent strip
 * along the bottom edge. Mirrors automatically in RTL/LTR.
 */
@Composable
private fun InvoiceHeader(shopName: String, phone: String, logoPath: String?) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    // Narrow card (phone dialog): smaller logo tile and title so
    // the shop name/phone column is not squeezed to a sliver by
    // the 36sp «فاتورة» / INVOICE title.
    val compactHeader = maxWidth < 380.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    topStart = MzRadius.lg,
                    topEnd = MzRadius.lg
                )
            )
            .background(MzGradients.heroDark())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compactHeader) 14.dp else 18.dp,
                    vertical = if (compactHeader) 14.dp else 20.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The owner's logo sits on a white tile so it reads
                // exactly as sent against the dark blue band; without
                // a logo the tile carries a storefront mark instead.
                Box(
                    modifier = Modifier
                        .size(if (compactHeader) 48.dp else 60.dp)
                        .clip(RoundedCornerShape(MzRadius.sm))
                        .background(Color.White.copy(alpha = 0.94f))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (rememberHasShopLogo(logoPath)) {
                        ShopLogoImage(
                            logoPath = logoPath,
                            modifier = Modifier.size(
                                if (compactHeader) 38.dp else 48.dp
                            )
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Storefront,
                            contentDescription = null,
                            tint = MzColors.Primary,
                            modifier = Modifier.size(
                                if (compactHeader) 26.dp else 32.dp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = com.moaz.cashier.ui.displayShopName(shopName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (phone.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "\u2066" + phone + "\u2069",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = tr("فاتورة"),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = if (compactHeader) 26.sp else 36.sp,
                        lineHeight = if (compactHeader) 30.sp else 40.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(MzRadius.pill))
                        .background(MzColors.Cyan)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(MzGradients.accent())
        )
    }
    }
}

/**
 * «فاتورة إلى:» customer block with a dashed underline on the start
 * side; invoice #id and date opposite it.
 */
@Composable
private fun BillToBlock(sale: Sale, customerName: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("فاتورة إلى:"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = readableSemanticColor(MzColors.Accent)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = customerName?.takeIf { it.isNotBlank() }
                    ?: tr("زبون عابر"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            DashedDivider()
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.widthIn(max = 150.dp)
        ) {
            Text(
                // Isolate so #123 keeps its order in RTL.
                text = "\u2066#" + sale.id + "\u2069",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = readableSemanticColor(MzColors.Primary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = formatInvoiceDateTime(sale.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2
            )
        }
    }
}

/** Payment method, voided mark and seller, kept from the old meta. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvoiceMetaChips(sale: Sale) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InfoPill(
            icon = Icons.Filled.Payments,
            text = tr(
                InvoiceFormatter.paymentMethodLabel(sale.paymentMethod)
            ),
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer
        )
        if (sale.voided) {
            InfoPill(
                icon = Icons.Filled.Block,
                text = tr("ملغاة"),
                container = MzColors.DangerSoft,
                // Soft container stays light in both themes, so the
                // plain danger red keeps its contrast on it.
                content = MzColors.Danger
            )
        }
    }
    if (sale.soldByName.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = tr("البائع") + ": " + sale.soldByName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InfoPill(
    icon: ImageVector,
    text: String,
    container: Color,
    content: Color
) {
    Surface(
        shape = RoundedCornerShape(MzRadius.pill),
        color = container,
        modifier = Modifier.widthIn(max = 260.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Column heads over the item rows: NO. / item / total. */
@Composable
private fun ItemsHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tr("رقم"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(34.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = tr("الأصناف"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = readableSemanticColor(MzColors.Accent),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = tr("الإجمالي"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = readableSemanticColor(MzColors.Accent)
        )
    }
    HorizontalDivider(
        color = readableSemanticColor(MzColors.Accent)
            .copy(alpha = 0.45f)
    )
}

/**
 * One sold line: NO. number, title (variant appended), a qty × price
 * or weight sub-line, add-ons under it, and the line total at the
 * end. priceMinor is the effective charged unit price; weight lines
 * have quantity 1, so it is the weighed line amount.
 */
@Composable
private fun InvoiceItemRow(
    index: Int,
    item: SaleItem,
    currency: CurrencyInfo
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(34.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(MzRadius.xs))
                    .background(
                        MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (index + 1).toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme
                        .onPrimaryContainer,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (item.variantName.isNotBlank()) {
                    item.productName + " — " + item.variantName
                } else {
                    item.productName
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val detail = when {
                item.weightGrams > 0 ->
                    InvoiceFormatter.formatWeightKg(item.weightGrams) +
                        " " + tr("كجم")
                // Scale price-mode line: the label carried only a
                // price, so a qty × price sub-line would just repeat
                // the line total.
                item.weightGrams < 0 -> null
                else -> trf(
                    "%s × %s",
                    item.quantity,
                    MoneyMath.format(item.priceMinor, currency)
                )
            }
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.addonsText.isNotBlank()) {
                Text(
                    text = "+ " + item.addonsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = readableSemanticColor(MzColors.Accent),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        MoneyText(
            minor = SaleCalculator.lineTotal(item.priceMinor, item.quantity),
            currency = currency,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 140.dp)
        )
    }
}

/**
 * Subtotal / discount / promo, the big gradient total band, then
 * paid, split breakdown, change and remaining debt (no tax).
 * Mirrors the field rules of InvoiceFormatter so screen and text
 * agree.
 */
@Composable
private fun InvoiceTotals(
    sale: Sale,
    currency: CurrencyInfo,
    customerPointsBalance: Long? = null
) {
    TotalRow(
        label = tr("المجموع الفرعي"),
        minor = sale.subtotalMinor,
        currency = currency
    )
    // discountMinor is the total: manual + promo + loyalty.
    val manualDiscountMinor = (sale.discountMinor -
        sale.promoDiscountMinor - sale.loyaltyDiscountMinor)
        .coerceAtLeast(0L)
    if (manualDiscountMinor > 0) {
        TotalRow(
            label = tr("الخصم"),
            minor = -manualDiscountMinor,
            currency = currency,
            color = readableSemanticColor(MzColors.Success)
        )
    }
    if (sale.promoCode.isNotBlank() || sale.promoDiscountMinor > 0) {
        TotalRow(
            label = if (sale.promoCode.isNotBlank()) {
                trf("خصم كود %s", sale.promoCode)
            } else {
                tr("خصم الكود")
            },
            minor = -sale.promoDiscountMinor,
            currency = currency,
            color = readableSemanticColor(MzColors.Success)
        )
    }
    if (sale.loyaltyDiscountMinor > 0) {
        TotalRow(
            label = trf(
                "خصم نقاط الولاء (%s نقطة)",
                sale.loyaltyPointsRedeemed
            ),
            minor = -sale.loyaltyDiscountMinor,
            currency = currency,
            color = readableSemanticColor(MzColors.Success)
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MzRadius.md))
            .background(MzGradients.hero())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("الإجمالي"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(12.dp))
            MoneyText(
                minor = sale.totalMinor,
                currency = currency,
                style = MoneyLargeStyle.copy(fontSize = 26.sp, lineHeight = 32.sp),
                color = Color.White,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.End,
                maxLines = 2
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    TotalRow(
        label = tr("المدفوع"),
        minor = sale.paidMinor,
        currency = currency
    )
    if (sale.paymentMethod == "split") {
        if (sale.cashPaidMinor > 0) {
            TotalRow(
                label = tr("مدفوع نقداً"),
                minor = sale.cashPaidMinor,
                currency = currency,
                indented = true
            )
        }
        if (sale.transferPaidMinor > 0) {
            TotalRow(
                label = tr("مدفوع تحويل"),
                minor = sale.transferPaidMinor,
                currency = currency,
                indented = true
            )
        }
    }
    val change = SaleCalculator.change(sale.paidMinor, sale.totalMinor)
    if (change > 0 && sale.creditMinor == 0L) {
        TotalRow(
            label = tr("الباقي للعميل"),
            minor = change,
            currency = currency,
            color = readableSemanticColor(MzColors.Success),
            bold = true
        )
    }
    val remaining = if (sale.creditMinor > 0) {
        sale.creditMinor
    } else {
        SaleCalculator.remaining(sale.totalMinor, sale.paidMinor)
    }
    if (remaining > 0 &&
        (sale.paymentMethod == "credit" ||
            sale.paymentMethod == "split" || sale.creditMinor > 0)
    ) {
        TotalRow(
            label = tr("المتبقي ديناً"),
            minor = remaining,
            currency = currency,
            color = readableSemanticColor(MzColors.Warning),
            bold = true
        )
    }
    if (sale.loyaltyPointsEarned > 0) {
        TotalRow(
            label = tr("نقاط ولاء مكتسبة"),
            minor = sale.loyaltyPointsEarned,
            currency = currency,
            color = readableSemanticColor(MzColors.Success),
            points = true
        )
    }
    if (customerPointsBalance != null &&
        (sale.loyaltyPointsEarned > 0 ||
            sale.loyaltyPointsRedeemed > 0 ||
            customerPointsBalance > 0)
    ) {
        TotalRow(
            label = tr("رصيد نقاط الولاء"),
            minor = customerPointsBalance,
            currency = currency,
            bold = true,
            points = true
        )
    }
}

@Composable
private fun TotalRow(
    label: String,
    minor: Long,
    currency: CurrencyInfo,
    color: Color = Color.Unspecified,
    bold: Boolean = false,
    indented: Boolean = false,
    points: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (indented) 16.dp else 0.dp,
                top = 3.dp,
                bottom = 3.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        if (points) {
            Text(
                text = trf("%s نقطة", minor),
                style = if (bold) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.bodyLarge
                },
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 170.dp)
            )
        } else {
            MoneyText(
                minor = minor,
                currency = currency,
                style = if (bold) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.bodyLarge
                },
                color = color,
                maxLines = 2,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 170.dp)
            )
        }
    }
}

/** Dark footer band: shop phone opposite CASHIER by MZ. */
@Composable
private fun InvoiceFooter(phone: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = MzRadius.lg,
                    bottomEnd = MzRadius.lg
                )
            )
            .background(MzGradients.heroDark())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = if (phone.isBlank()) {
            Arrangement.Center
        } else {
            Arrangement.SpaceBetween
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (phone.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Icon(
                    imageVector = Icons.Filled.Phone,
                    contentDescription = null,
                    tint = MzColors.Cyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    // Isolate so +249… keeps its order in RTL.
                    text = "\u2066" + phone + "\u2069",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
        }
        Text(
            text = "CASHIER",
            style = MaterialTheme.typography.labelLarge.copy(
                letterSpacing = 2.sp
            ),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

/** Receipt-style dashed rule between invoice sections. */
@Composable
private fun DashedDivider() {
    val color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = size.height,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(10f, 8f),
                0f
            )
        )
    }
}

private fun formatInvoiceDateTime(millis: Long): String {
    val pattern = if (AppLanguage.isArabic) {
        "d MMM yyyy، h:mm a"
    } else {
        "d MMM yyyy, h:mm a"
    }
    val locale = if (AppLanguage.isArabic) {
        Locale.forLanguageTag("ar-u-nu-latn")
    } else {
        Locale.ENGLISH
    }
    return SimpleDateFormat(pattern, locale).format(Date(millis))
}
