package app.web.drjackycv.data.chat.mapper

import app.web.drjackycv.data.chat.database.entity.MessageEntity
import app.web.drjackycv.domain.chat.entity.Message

/**
 * 负责 Message 实体的转换
 */
object MessageMapper {

    /**
     * 将 data 层的 MessageEntity 转换为 domain 层的 Message
     */
    fun mapToDomain(entity: MessageEntity): Message {
        return Message(
            id = entity.id,
            chatId = entity.chatId,
            content = entity.content,
            imageData = entity.imageData,
            linkedMessageId = entity.linkedMessageId,
            platformType = entity.platformType,
            createdAt = entity.createdAt
        )
    }

    /**
     * 将 domain 层的 Message 转换为 data 层的 MessageEntity
     */
    fun mapToEntity(domain: Message): MessageEntity {
        return MessageEntity(
            id = domain.id,
            chatId = domain.chatId,
            content = domain.content,
            imageData = domain.imageData,
            linkedMessageId = domain.linkedMessageId,
            platformType = domain.platformType,
            createdAt = domain.createdAt
        )
    }

    /**
     * 将 MessageEntity 列表转换为 Message 列表
     */
    fun mapToDomainList(entities: List<MessageEntity>): List<Message> {
        return entities.map { mapToDomain(it) }
    }
}