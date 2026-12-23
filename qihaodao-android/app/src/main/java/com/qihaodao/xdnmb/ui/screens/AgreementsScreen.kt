package com.qihaodao.xdnmb.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qihaodao.xdnmb.BuildConfig
import com.qihaodao.xdnmb.ui.common.AppCard
import com.qihaodao.xdnmb.ui.common.openInBrowser

/**
 * 服务条款与隐私。
 *
 * 站点自己有一份《免责声明+知识产权协议+隐私政策》（串 `No.11689471`），
 * 那份约束的是**在岛上发布内容的人**。本应用是第三方客户端，
 * 连内容都不提供、不存储、不审核，所以要写的是**比它更弱的一层**：
 * 只承担「工具本身」的责任。
 */
@Composable
fun AgreementsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
    ) {
        Text(
            "版本 ${BuildConfig.VERSION_NAME}｜最近更新：随本版本发布",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "使用七号岛即表示您已阅读并同意以下条款。若不同意，请停止使用并卸载本应用。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))

        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Paragraph(
                    "一、服务性质",
                    "七号岛是 X 岛揭示板（nmbxd.com）的第三方浏览客户端，由个人独立开发。\n\n" +
                        "本应用不提供、不存储、不审核、不修改任何论坛内容，仅按照站点公开的接口" +
                        "读取并呈现数据，作用相当于一个专用的浏览器。应用内全部内容的著作权归" +
                        "原发布者及 X 岛平台所有。",
                )
                Paragraph(
                    "二、与 X 岛的关系",
                    "本应用与 X 岛官方不存在任何隶属、合作、赞助或授权关系，也不代表官方立场。\n\n" +
                        "本应用的名称、图标与界面设计仅代表本应用自身。若相关权利人认为本应用" +
                        "存在不当使用，可联系开发者，我们将及时处理。",
                )
                Paragraph(
                    "三、免责声明",
                    "本应用按「现状」提供，不对可用性、及时性、安全性或适用性作出任何明示或" +
                        "默示的保证。\n\n" +
                        "因网络故障、站点服务中断、接口调整、政策变化、设备故障或其他不可抗力" +
                        "导致服务不可用、数据丢失或访问异常，本应用不承担责任。\n\n" +
                        "用户在使用本应用过程中的一切行为及其后果，由用户本人负责。" +
                        "用户应自行判断所浏览内容的真实性与合法性。",
                )
                Paragraph(
                    "四、用户行为",
                    "使用本应用浏览与发表内容时，应遵守您所在地区的法律法规以及 X 岛平台的" +
                        "各项规定（详见全岛总版规）。\n\n" +
                        "本应用不对用户发布的内容作任何审核，也不代替用户承担由此产生的责任。",
                )
                Paragraph(
                    "五、外部链接",
                    "应用内可能打开指向站外的链接。此类内容由第三方提供，本应用无法控制，" +
                        "亦不为其内容、安全性与合法性负责。",
                )
                Paragraph(
                    "六、隐私政策（本应用实质上是单机软件）",
                    "本应用没有属于开发者的服务器：不存在任何由本应用运营的后端、账号系统、" +
                        "统计或中转服务。您在应用内的一切数据，都在您的手机与 X 岛服务器之间" +
                        "直接往返，不会上传到开发者一侧，开发者也无从获取。\n\n" +
                        "本应用不提供、不托管任何内容：您看到的所有串、回应与图片都来自 X 岛，" +
                        "本应用只负责取回并显示，自身不产生内容。\n\n" +
                        "· 饼干（userhash）：仅保存在本机，除按您的操作向 X 岛服务器发送外，" +
                        "不向任何第三方传输，也不随系统备份同步。您可在「饼干管理」中随时删除。\n" +
                        "· 浏览历史、我的发言、屏蔽名单、订阅 ID、阅读位置：均仅保存在本机，可随时清除。\n" +
                        "· 图片加载：由客户端图片库直接向 X 岛及其图床请求，不经由任何中间服务器。\n" +
                        "· 订阅与追更：订阅关系保存在 X 岛服务器上、由订阅 ID 识别，" +
                        "本应用只是按需读取，不额外留存副本。\n" +
                        "· 相机：**仅**用于扫描饼干二维码（导入饼干）与识别图片中的二维码。" +
                        "不扫描时不会调起相机，也不会录制或上传任何画面。这是本应用申请的唯一" +
                        "敏感权限，拒绝后其余功能不受影响。\n" +
                        "· 存储写入权限仅用于 Android 9 及以下版本保存图片；Android 10 起改用系统" +
                        "媒体库，不再申请该权限。\n" +
                        "· 应用不申请通讯录、位置、麦克风等与功能无关的权限。",
                )
                // X 岛平台整体的隐私政策（站点官方声明，串 No.11689471），在浏览器打开
                val context = LocalContext.current
                Text(
                    "X 岛平台隐私政策（站点官方声明）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        openInBrowser(context, "https://www.nmbxd.com/t/11689471")
                    },
                )
                Spacer(Modifier.height(16.dp))
                Paragraph(
                    "七、内容与未成年提示",
                    "X 岛为公开的匿名讨论区，内容由用户自行发布，可能包含不适合未成年人的信息。" +
                        "请未成年人及其监护人自行判断是否使用本应用。",
                )
                Paragraph(
                    "八、条款变更",
                    "本条款可能随版本更新而调整，调整后将在应用内展示。" +
                        "继续使用即视为接受变更后的条款。",
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))
                Paragraph(
                    "开源组件",
                    "Jetpack Compose（Google）、OkHttp（Square）、Coil、kotlinx.serialization" +
                        "（JetBrains）、ZXing（ZXing Project）。上述组件按其各自的开源许可使用。",
                )
                Paragraph(
                    "致谢",
                    "感谢 X 岛揭示板提供的数据与服务，以及蓝岛在交互设计上给予的参考。" +
                        "Oa5pHuB肥哥对本项目各方面特别是订阅夹部分提出了许多优秀反馈与意见。",
                )
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun Paragraph(title: String, body: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(16.dp))
}
