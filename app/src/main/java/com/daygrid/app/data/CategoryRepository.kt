package com.daygrid.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class CategoryRepository(private val dao: CategoryDao) {
    suspend fun insert(category: Category): Long = dao.insert(category)

    suspend fun insertDefaults(): Int {
        dao.insertAll(Category.DEFAULT_CATEGORIES)
        return Category.DEFAULT_CATEGORIES.size
    }

    suspend fun update(category: Category): Int = dao.update(category)

    suspend fun delete(category: Category): Int = dao.delete(category)

    fun getAllCategories(): Flow<List<Category>> = dao.getAllCategories()

    fun getDefaultCategories(): Flow<List<Category>> = dao.getDefaultCategories()

    fun getCategoryById(id: Long): Flow<Category?> = dao.getCategoryById(id)

    suspend fun deleteNonDefault(id: Long): Int = dao.deleteNonDefaultCategory(id)

    fun getCategoryName(id: Long): Flow<String> = dao.getCategoryById(id).map { it?.name ?: "" }
}