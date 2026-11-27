package com.example.data.local

import kotlinx.coroutines.flow.Flow

class SosLocalRepository(private val dao: SosDao) {

    val emergencyContacts: Flow<List<EmergencyContactEntity>> = dao.observeAllContacts()

    val sosIncidents: Flow<List<SosIncidentEntity>> = dao.observeAllIncidents()

    suspend fun getContactsSnapshot(): List<EmergencyContactEntity> = dao.getContactsSnapshot()

    suspend fun saveContact(contact: EmergencyContactEntity): Long = dao.insertContact(contact)

    suspend fun updateContact(contact: EmergencyContactEntity) = dao.updateContact(contact)

    suspend fun deleteContact(id: Long) = dao.deleteContactById(id)

    suspend fun saveOrUpdateIncident(incident: SosIncidentEntity) = dao.insertOrUpdateIncident(incident)

    suspend fun deleteIncident(id: String) = dao.deleteIncidentById(id)
}
