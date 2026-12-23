package com.qihaodao.xdnmb.data.net

/** 所有业务异常都带一句可以直接展示给用户的中文说明。 */
open class NmbException(
    val userMessage: String,
    cause: Throwable? = null
) : Exception(userMessage, cause)

/** 服务端明确返回的业务错误（例如「该串不存在」「未应用饼干」）。 */
class NmbBusinessException(userMessage: String, val raw: String? = null) :
    NmbException(userMessage)

/** 网络层失败：超时、DNS、连接被拒等。 */
class NmbNetworkException(userMessage: String, cause: Throwable? = null) :
    NmbException(userMessage, cause)

/** 返回体无法解析成预期结构。 */
class NmbParseException(userMessage: String, cause: Throwable? = null) :
    NmbException(userMessage, cause)
