package com.example.postopeprom.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.postopeprom.data.local.entity.IssuedStudyIdEntity
import com.example.postopeprom.data.local.entity.PatientEntity
import com.example.postopeprom.data.local.entity.StudyIdHistoryEntity
import com.example.postopeprom.data.local.entity.SurgeryEndHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PatientDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(patient: PatientEntity)

    @Update
    suspend fun update(patient: PatientEntity)

    /**
     * REPLACE upsert는 SQLite가 부모 행을 지웠다 넣으면서
     * 평가·응답을 CASCADE로 같이 지웁니다. 병동에서 DND·메모·종료 시각만
     * 바꿔도 설문이 사라지므로 insert/update로 나눕니다.
     */
    @Transaction
    suspend fun upsert(patient: PatientEntity) {
        if (getByStudyId(patient.studyId) == null) {
            insert(patient)
        } else {
            update(patient)
        }
    }

    @Query("SELECT * FROM patients WHERE study_id = :studyId LIMIT 1")
    suspend fun getByStudyId(studyId: String): PatientEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSurgeryEndChange(change: SurgeryEndHistoryEntity)

    @Query("SELECT * FROM surgery_end_history WHERE study_id = :studyId ORDER BY changed_at_epoch_ms")
    suspend fun listSurgeryEndChanges(studyId: String): List<SurgeryEndHistoryEntity>

    @Query("SELECT * FROM surgery_end_history ORDER BY changed_at_epoch_ms")
    suspend fun listAllSurgeryEndChanges(): List<SurgeryEndHistoryEntity>

    @Query("DELETE FROM surgery_end_history WHERE study_id = :studyId")
    suspend fun deleteSurgeryEndChanges(studyId: String)

    @Query("DELETE FROM surgery_end_history")
    suspend fun deleteAllSurgeryEndChanges()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStudyIdChange(change: StudyIdHistoryEntity)

    @Query("SELECT * FROM study_id_history WHERE study_id = :studyId ORDER BY changed_at_epoch_ms")
    suspend fun listStudyIdChanges(studyId: String): List<StudyIdHistoryEntity>

    @Query("SELECT * FROM study_id_history ORDER BY changed_at_epoch_ms")
    suspend fun listAllStudyIdChanges(): List<StudyIdHistoryEntity>

    @Query("DELETE FROM study_id_history WHERE study_id = :studyId")
    suspend fun deleteStudyIdChanges(studyId: String)

    @Query("DELETE FROM study_id_history")
    suspend fun deleteAllStudyIdChanges()

    /** 쓴 Study ID 기록. 전체·환자 삭제에서도 지우지 않습니다(다음 번호 제안용). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIssuedStudyId(issued: IssuedStudyIdEntity)

    @Query("SELECT study_id FROM issued_study_ids")
    suspend fun listIssuedStudyIds(): List<String>

    /** 그 등록에서 처음 쓴 번호일 때만 지웁니다(예전에 지운 환자가 먼저 쓴 기록은 남김). */
    @Query("DELETE FROM issued_study_ids WHERE study_id = :studyId AND issued_at_epoch_ms = :issuedAtEpochMs")
    suspend fun deleteIssuedStudyId(studyId: String, issuedAtEpochMs: Long)

    @Query("SELECT * FROM patients ORDER BY created_at_epoch_ms DESC")
    fun observeAll(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients ORDER BY created_at_epoch_ms DESC")
    suspend fun listAll(): List<PatientEntity>

    @Query("DELETE FROM patients")
    suspend fun deleteAll()

    @Query("DELETE FROM patients WHERE study_id = :studyId")
    suspend fun deleteByStudyId(studyId: String)

    @Query(
        """
        SELECT * FROM patients
        WHERE is_preop_only = 0
          AND patient_registration_number = :reg
        LIMIT 1
        """
    )
    suspend fun findPostopByRegistrationNumber(reg: String): PatientEntity?

    @Query(
        """
        SELECT p.* FROM patients p
        INNER JOIN assessments a ON a.study_id = p.study_id
        WHERE p.is_preop_only = 1
          AND p.patient_registration_number = :reg
          AND a.target_hour = 0
          AND a.patient_finalized = 0
        ORDER BY p.created_at_epoch_ms DESC
        LIMIT 1
        """
    )
    suspend fun findOpenPreopByRegistrationNumber(reg: String): PatientEntity?
}
