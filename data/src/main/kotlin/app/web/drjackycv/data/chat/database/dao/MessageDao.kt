package app.web.drjackycv.data.chat.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.web.drjackycv.data.chat.database.entity.MessageEntity

@Dao
interface MessageDao {

    @Query("SELECT * FROM messages WHERE chat_id=:chatInt")
    suspend fun loadMessages(chatInt: Int): List<MessageEntity>

    @Insert
    suspend fun addMessages(vararg messages: MessageEntity): Array<Long>

    @Update
    suspend fun editMessages(vararg message: MessageEntity):Int

    @Delete
    suspend fun deleteMessages(vararg message: MessageEntity): Int
}