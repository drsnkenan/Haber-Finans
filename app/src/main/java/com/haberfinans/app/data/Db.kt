package com.haberfinans.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "articles", indices = [Index("publishedAt"), Index("bookmarked")])
data class ArticleEntity(
    @PrimaryKey val id: String,
    val sourceName: String,
    val title: String,
    val intro: String,
    val link: String,
    val publishedAt: Long,
    val fetchedAt: Long,
    /** Comma-wrapped category ids, e.g. ",ekonomi,bankacilik," */
    val categories: String,
    val imageUrl: String?,
    val fullTextJson: String?,
    val textOrigin: String?,
    val bookmarked: Boolean = false,
    val read: Boolean = false,
    val feedContentHtml: String?,
    /** Plain body text for local search. */
    val searchText: String = "",
)

/** Light row for lists (no body text loaded). */
data class ArticleRow(
    val id: String,
    val sourceName: String,
    val title: String,
    val intro: String,
    val publishedAt: Long,
    val imageUrl: String?,
    val bookmarked: Boolean,
    val read: Boolean,
    val hasFullText: Boolean,
)

@Entity(tableName = "source_state")
data class SourceStateEntity(
    @PrimaryKey val url: String,
    val etag: String?,
    val lastModified: String?,
    val status: String,
    val lastError: String?,
    val lastCheckedAt: Long,
    val lastItemCount: Int,
)

private const val ROW = "id, sourceName, title, intro, publishedAt, imageUrl, bookmarked, read, COALESCE(fullTextJson IS NOT NULL AND textOrigin != 'FALLBACK', 0) AS hasFullText"

@Dao
interface ArticleDao {
    @Query("SELECT $ROW FROM articles WHERE categories LIKE '%,' || :category || ',%' ORDER BY publishedAt DESC LIMIT 300")
    fun observeCategory(category: String): Flow<List<ArticleRow>>

    @Query("SELECT $ROW FROM articles WHERE bookmarked = 1 ORDER BY publishedAt DESC")
    fun observeBookmarks(): Flow<List<ArticleRow>>

    @Query("SELECT $ROW FROM articles WHERE title LIKE '%' || :q || '%' OR intro LIKE '%' || :q || '%' OR searchText LIKE '%' || :q || '%' ORDER BY publishedAt DESC LIMIT 200")
    suspend fun search(q: String): List<ArticleRow>

    @Query("SELECT * FROM articles WHERE id = :id")
    suspend fun get(id: String): ArticleEntity?

    @Query("SELECT * FROM articles WHERE id = :id")
    fun observe(id: String): Flow<ArticleEntity?>

    @Query("SELECT EXISTS(SELECT 1 FROM articles WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Query("SELECT id, title FROM articles WHERE fetchedAt >= :since")
    suspend fun recentTitles(since: Long): List<IdTitle>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<ArticleEntity>)

    @Query("SELECT categories FROM articles WHERE id = :id")
    suspend fun categoriesOf(id: String): String?

    @Query("UPDATE articles SET categories = :categories WHERE id = :id")
    suspend fun setCategories(id: String, categories: String)

    @Query("UPDATE articles SET fullTextJson = :json, textOrigin = :origin, searchText = :searchText WHERE id = :id")
    suspend fun setFullText(id: String, json: String, origin: String, searchText: String)

    @Query("UPDATE articles SET bookmarked = :value WHERE id = :id")
    suspend fun setBookmarked(id: String, value: Boolean)

    @Query("UPDATE articles SET read = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM articles WHERE bookmarked = 0 AND publishedAt < :olderThan")
    suspend fun deleteOlderThan(olderThan: Long): Int

    @Query("DELETE FROM articles WHERE bookmarked = 0 AND id NOT IN (SELECT id FROM articles WHERE bookmarked = 0 ORDER BY publishedAt DESC LIMIT :keep)")
    suspend fun deleteBeyond(keep: Int): Int

    @Query("SELECT id FROM articles WHERE fullTextJson IS NULL AND read = 0 AND categories LIKE '%,' || :category || ',%' ORDER BY publishedAt DESC LIMIT :limit")
    suspend fun withoutFullText(category: String, limit: Int): List<String>

    @Query("DELETE FROM articles WHERE bookmarked = 0")
    suspend fun clearNonBookmarked(): Int

    @Query("SELECT COUNT(*) FROM articles")
    fun observeCount(): Flow<Int>
}

data class IdTitle(val id: String, val title: String)

@Dao
interface SourceStateDao {
    @Query("SELECT * FROM source_state WHERE url = :url")
    suspend fun get(url: String): SourceStateEntity?

    @Upsert
    suspend fun upsert(state: SourceStateEntity)

    @Query("SELECT * FROM source_state")
    fun observeAll(): Flow<List<SourceStateEntity>>
}

@Database(entities = [ArticleEntity::class, SourceStateEntity::class], version = 1, exportSchema = false)
abstract class NewsDatabase : RoomDatabase() {
    abstract fun articles(): ArticleDao
    abstract fun sources(): SourceStateDao
}
