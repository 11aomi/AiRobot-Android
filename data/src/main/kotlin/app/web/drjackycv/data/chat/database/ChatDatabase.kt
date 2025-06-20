package app.web.drjackycv.data.chat.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.web.drjackycv.data.chat.database.dao.ChatRoomDao
import app.web.drjackycv.data.chat.database.dao.MessageDao
import app.web.drjackycv.data.chat.database.entity.APITypeConverter
import app.web.drjackycv.data.chat.database.entity.ChatRoomEntity
import app.web.drjackycv.data.chat.database.entity.MessageEntity

@Database(entities = [ChatRoomEntity::class, MessageEntity::class], version = 1)
@TypeConverters(APITypeConverter::class)
abstract class ChatDatabase : RoomDatabase() {

    abstract fun chatRoomDao(): ChatRoomDao
    abstract fun messageDao(): MessageDao
}