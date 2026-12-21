# 项目 JSON 均为手动构建（JsonObject / JsonPrimitive），未使用 @Serializable 反射序列化，
# 默认 R8 规则足够；若后续引入反射 / 序列化代理，在这里补充 keep 规则。
