package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, FavoriteTemplateEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "samar_editz_db"
                ).fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class LocalStudioRepository(private val dao: ProjectDao) {
    val allProjects = dao.getAllProjects()
    val favoriteTemplateIds = dao.getFavoriteTemplateIds()

    suspend fun getProject(id: Long): ProjectEntity? = dao.getProjectById(id)

    suspend fun saveProject(project: ProjectEntity): Long {
        val stamped = project.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) {
            dao.insertProject(stamped)
        } else {
            dao.updateProject(stamped)
            stamped.id
        }
    }

    suspend fun deleteProject(id: Long) = dao.deleteProjectById(id)

    suspend fun duplicateProject(project: ProjectEntity): Long {
        return dao.insertProject(
            project.copy(
                id = 0L,
                title = "${project.title} Copy",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(templateId: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(templateId)
        } else {
            dao.addFavorite(FavoriteTemplateEntity(templateId))
        }
    }
}
