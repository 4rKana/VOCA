package id.voca.audio.core.data.repository

import id.voca.audio.core.data.local.ProjectDao
import id.voca.audio.core.data.local.ProjectEntity
import kotlinx.coroutines.flow.Flow

class ProjectRepository(
    private val projectDao: ProjectDao,
) {
    fun observeAll(): Flow<List<ProjectEntity>> = projectDao.observeAll()

    fun observeByPreset(presetId: Long): Flow<List<ProjectEntity>> = projectDao.observeByPreset(presetId)

    suspend fun getById(id: Long): ProjectEntity? = projectDao.getById(id)

    suspend fun saveProject(project: ProjectEntity): Long = projectDao.upsert(project)

    suspend fun deleteProject(id: Long): Boolean = projectDao.deleteById(id) > 0
}
