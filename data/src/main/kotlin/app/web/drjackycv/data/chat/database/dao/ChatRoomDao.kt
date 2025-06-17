package app.web.drjackycv.data.chat.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.web.drjackycv.data.chat.database.entity.ChatRoomEntity

@Dao
interface ChatRoomDao {

    @Query("SELECT * FROM chats ORDER BY created_at DESC")
    suspend fun getChatRooms(): List<ChatRoomEntity>

    @Insert
    suspend fun addChatRoom(chatRoom: ChatRoomEntity): Long

    @Update
    suspend fun editChatRoom(chatRoom: ChatRoomEntity): Int

    @Delete
    suspend fun deleteChatRooms(vararg chatRooms: ChatRoomEntity): Int
}