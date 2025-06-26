package app.web.drjackycv.data.chat.mapper

import app.web.drjackycv.data.chat.database.entity.ChatRoomEntity
import app.web.drjackycv.domain.chat.entity.ChatRoom

/**
 * 负责 ChatRoom 实体的转换
 */
object ChatRoomMapper {

    /**
     * 将 data 层的 ChatRoomEntity 转换为 domain 层的 ChatRoom
     */
    fun mapToDomain(entity: ChatRoomEntity): ChatRoom {
        return ChatRoom(
            id = entity.id,
            title = entity.title,
            enabledPlatforms = entity.enabledPlatform,
            createdAt = entity.createdAt
        )
    }

    /**
     * 将 domain 层的 ChatRoom 转换为 data 层的 ChatRoomEntity
     */
    fun mapToEntity(domain: ChatRoom): ChatRoomEntity {
        return ChatRoomEntity(
            id = domain.id,
            title = domain.title,
            enabledPlatform = domain.enabledPlatforms,
            createdAt = domain.createdAt
        )
    }

    /**
     * 将 ChatRoomEntity 列表转换为 ChatRoom 列表
     */
    fun mapToDomainList(entities: List<ChatRoomEntity>): List<ChatRoom> {
        return entities.map { mapToDomain(it) }
    }
}