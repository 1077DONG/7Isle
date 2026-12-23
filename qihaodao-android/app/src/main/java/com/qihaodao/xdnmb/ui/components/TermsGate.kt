package com.qihaodao.xdnmb.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 首次使用前的服务条款与隐私条款（1.3.5b）。
 *
 * 要点：
 *  - **必须勾选才能继续**。不勾选时按钮不可用，返回键与点外部也关不掉这层
 *    —— 同意是使用的前提，一个能随手关掉的同意书等于没有。
 *  - 只在**从未同意**（或条款改版后版本号变大）时出现一次，见 `SettingsStore.TERMS_VERSION`。
 *  - 文本刻意写清三件事：这是第三方客户端、数据只在这台机器上、请求直连站点。
 *    这三条决定了用户该担心什么、不该担心什么，比笼统的免责声明有用。
 *
 * 1.3.6c：**不再用 Dialog 承载**。对话框窗口是由系统单独给的，Android 会把它限制在
 * 状态栏与手势条之内，窗口内部的 padding 也拿不到真实 inset —— 于是「同意并开始使用」
 * 在竖屏上被底部裁掉一半，改 padding 也没用。改成同一棵视图树里的全屏覆盖层，
 * `WindowInsets.safeDrawing` 才读得到真实安全区。
 */
@Composable
fun TermsGate(onAccept: () -> Unit) {
    var agreed by remember { mutableStateOf(false) }

    // 不同意就不能离开这一层：系统返回键一并吃掉
    BackHandler(enabled = true) { /* 故意什么都不做 */ }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        // 平板横屏（本项目的第一场景）上铺满一行会有一百多个字，读不下去；
        // 与正文阅读栏同一个思路：居中、限宽，手机上自然还是满宽。
        Box(
            Modifier
                .fillMaxSize()
                // 吞掉所有触摸，别让下面的页面在背后被点动
                .pointerInput(Unit) { detectTapGestures { } }
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxHeight()
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                Text(
                    "服务条款与隐私条款",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "开始使用七号岛之前，请您阅读以下内容。勾选下方选项后即可继续。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Section(
                        "一、关于本应用",
                        "七号岛是 X 岛揭示板（www.nmbxd1.com）的第三方客户端，" +
                            "由个人独立开发与维护，与站点运营方没有隶属或合作关系，" +
                            "也不代表站点立场。您在站内发布的内容、拥有的饼干，均由站点管理。",
                    )
                    Section(
                        "二、站点条款同样适用",
                        "本应用只改变「怎么看」，不改变「能发什么」。您在站内的浏览与发言，" +
                            "仍须遵守站点公布的规则与当地法律法规；违规内容由站点与您本人负责，" +
                            "与客户端作者无关。对违规内容的处理，请通过站内的举报渠道进行。",
                    )
                    Section(
                        "三、您的数据在哪里",
                        "饼干、订阅、浏览历史、我的发言、屏蔽名单、颜文字与各项设置，" +
                            "全部只保存在这台设备上。本应用没有账号体系，" +
                            "也没有任何属于作者的服务器，因此作者既看不到、也无法恢复您的数据。",
                    )
                    Section(
                        "四、网络请求",
                        "应用直接向站点（www.nmbxd1.com 及其图片域名）发起请求，请求内容与用浏览器访问时相同，" +
                            "包括您的饼干。作者不设中转、不记录日志、不做统计，" +
                            "应用内也没有任何广告或第三方统计、推送 SDK。",
                    )
                    Section(
                        "五、图片与内容的版权",
                        "站内的文字、图片与头像均归发布者或原作者所有。" +
                            "保存、分享只供您个人查看与交流使用，请勿用于商业用途或再次传播侵权内容。",
                    )
                    Section(
                        "六、数据可能丢失",
                        "更换设备、卸载重装、清除应用数据都会让本地内容丢失，且无法找回。" +
                            "重要内容请先在「我的 → 其他 → 数据备份与迁移」中导出备份，并自行妥善保管备份文件。",
                    )
                    Section(
                        "七、条款的变更",
                        "本条款如有实质修改，应用会在启动时再次请您阅读并同意；" +
                            "继续使用即表示您接受修改后的条款。上述内容之外的情形，" +
                            "以站点公布的服务条款与隐私政策为准。",
                    )
                    Spacer(Modifier.height(8.dp))
                }

                HorizontalDivider()
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it })
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "我已阅读并同意上述服务条款与隐私条款",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = onAccept,
                        enabled = agreed,
                        modifier = Modifier.widthIn(min = 132.dp),
                    ) { Text("同意并开始使用") }
                }
                if (!agreed) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "不同意上述条款时将无法使用本应用。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

/** 条款里的一小节：标题 + 正文。 */
@Composable
private fun Section(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // 段落之间的行距宽一点，长文在手机上才读得下去
            lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 1.15f,
        )
    }
}
