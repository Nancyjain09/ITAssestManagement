<template>
  <div class="dashboard">
    <h1>👤 Patient Dashboard</h1>
    <p>Welcome Patient! Get well soon!!.</p>

    <!-- keep your existing logout behavior intact -->
    <button @click="logout" class="btn logout-btn">Logout</button>

    <div v-if="error" class="error">{{ error }}</div>

    <div v-else>
      <!-- Profile -->
      <div v-if="loadingProfile" class="loading">Loading profile...</div>
      <div v-else class="profile-card">
        <h2>{{ profile.fullName || profile.name || 'Your Profile' }}</h2>
        <p><strong>DOB:</strong> {{ formatDate(profile.dob) }}</p>
        <p><strong>Gender:</strong> {{ profile.gender || '-' }}</p>
        <p><strong>Contact:</strong> {{ profile.contact || profile.contactNumber || '-' }}</p>
        <p><strong>Email:</strong> {{ profile.email || '-' }}</p>
        <p><strong>Address:</strong> {{ profile.address || '-' }}</p>
        <p><strong>Blood Group:</strong> {{ profile.bloodGroup || '-' }}</p>
        <p><strong>Allergies:</strong> {{ profile.allergies || '-' }}</p>
      </div>

      <!-- Visit history -->
      <div class="visits-section">
        <h3>Visit History</h3>
        <div v-if="loadingVisits" class="loading">Loading visits...</div>

        <div v-else>
          <div v-if="visits.length === 0" class="empty">No visits found.</div>

          <div v-for="visit in visits" :key="visit.visitId || visit.id" class="visit-card">
            <div class="visit-header">
              <div>
                <strong>{{ formatDate(visit.date || visit.visitDate) }}</strong>
                <div class="small">Doctor: {{ visit.doctor || visit.doctorName || '-' }}</div>
                <div class="small">Diagnosis: {{ visit.diagnosis || '-' }}</div>
              </div>

              <div>
                <button @click="toggleDetails(visit)">{{ visit.showDetails ? 'Hide' : 'View' }} Details</button>
              </div>
            </div>

            <div v-if="visit.showDetails" class="visit-details">
              <p><strong>Symptoms:</strong> {{ visit.symptoms || '-' }}</p>
              <p><strong>Diagnosis:</strong> {{ visit.diagnosis || '-' }}</p>

              <div v-if="visit.prescriptions && visit.prescriptions.length">
                <strong>Prescriptions:</strong>
                <table class="prescriptions">
                  <thead>
                    <tr>
                      <th>Medicine</th>
                      <th>Dosage / Frequency</th>
                      <th>Duration</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="(p, idx) in visit.prescriptions" :key="idx">
                      <td>{{ p.medicine || p.name || '-' }}</td>
                      <td>{{ p.dosage || p.frequency || '-' }}</td>
                      <td>{{ p.duration || '-' }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>

              <p v-if="visit.notes"><strong>Notes:</strong> {{ visit.notes }}</p>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import axios from 'axios';

export default {
  name: 'PatientDashboard',
  data() {
    return {
      profile: {},
      visits: [],
      loadingProfile: true,
      loadingVisits: true,
      error: null
    };
  },
  methods: {
    // keep your original logout unchanged
    logout() {
      localStorage.removeItem('token');
      localStorage.removeItem('role');
      this.$router.push('/login');
    },

    async fetchProfile(patientId, token) {
      try {
        const res = await axios.get(`/api/patients/${patientId}`, {
          headers: { Authorization: `Bearer ${token}` }
        });
        this.profile = res.data || {};
      } catch (err) {
        console.error('fetchProfile error', err);
        this.error = 'Failed to load profile. ' + (err.response && err.response.data && err.response.data.message ? err.response.data.message : '');
      } finally {
        this.loadingProfile = false;
      }
    },

    async fetchVisits(patientId, token) {
      try {
        const res = await axios.get(`/api/visits/patient/${patientId}`, {
          headers: { Authorization: `Bearer ${token}` }
        });
        // add showDetails flag for UI control
        this.visits = (res.data || []).map(v => ({ ...v, showDetails: false, fullLoaded: false }));
      } catch (err) {
        console.error('fetchVisits error', err);
        this.error = 'Failed to load visits. ' + (err.response && err.response.data && err.response.data.message ? err.response.data.message : '');
      } finally {
        this.loadingVisits = false;
      }
    },

    async toggleDetails(visit) {
      visit.showDetails = !visit.showDetails;

      // if showing details and not yet fully loaded, fetch visit detail
      if (visit.showDetails && !visit.fullLoaded && (visit.visitId || visit.id)) {
        try {
          const token = localStorage.getItem('token');
          const visitId = visit.visitId || visit.id;
          const res = await axios.get(`/api/visits/${visitId}`, {
            headers: { Authorization: `Bearer ${token}` }
          });
          const data = res.data || {};

          // merge fields from detailed object
          visit.symptoms = data.symptoms || visit.symptoms;
          visit.diagnosis = data.diagnosis || visit.diagnosis;
          visit.prescriptions = data.prescriptions || visit.prescriptions || [];
          visit.notes = data.notes || data.additionalNotes || visit.notes;
          visit.fullLoaded = true;
        } catch (err) {
          console.error('fetchVisitDetail error', err);
          this.error = 'Failed to load visit details.';
        }
      }
    },

    formatDate(d) {
      if (!d) return '-';
      const dt = new Date(d);
      if (isNaN(dt)) return d;
      return dt.toLocaleDateString();
    },

    // simple JWT payload decoder (client-side) - not verification, just read payload
    decodeJwt(token) {
      try {
        const parts = token.split('.');
        if (parts.length !== 3) return null;
        const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
        return payload;
      } catch (e) {
        return null;
      }
    }
  },

  async mounted() {
    const token = localStorage.getItem('token');
    if (!token) {
      // no token -> redirect to login
      this.$router.push('/login');
      return;
    }

    // locate patientId: try multiple common places (localStorage keys or token payload)
    let patientId = localStorage.getItem('patientId') || localStorage.getItem('userId') || localStorage.getItem('id');

    if (!patientId) {
      const payload = this.decodeJwt(token);
      if (payload) {
        // check common claim names
        patientId = payload.patientId || payload.userId || payload.sub || payload.id;
      }
    }

    if (!patientId) {
      this.error = 'Patient ID not found. Please set `patientId` in localStorage or ensure your token contains user id claim.';
      this.loadingProfile = this.loadingVisits = false;
      return;
    }

    // fetch profile and visits in parallel
    await Promise.all([this.fetchProfile(patientId, token), this.fetchVisits(patientId, token)]);
  }
};
</script>

<style scoped>
.dashboard { max-width: 900px; margin: 2rem auto; font-family: Arial, Helvetica, sans-serif; padding: 1rem; }
.logout-btn { float: right; background:#e53e3e;color:white;border:none;padding:0.4rem 0.8rem;border-radius:6px;cursor:pointer;}
.profile-card { background:#f7fafc;padding:1rem;border-radius:8px;margin-top:1rem}
.visits-section { margin-top:1.5rem;}
.visit-card { border:1px solid #edf2f7;padding:1rem;border-radius:8px;margin-bottom:1rem}
.visit-header { display:flex;justify-content:space-between;align-items:center}
.visit-details{ margin-top:0.75rem;background:#fff;padding:0.75rem;border-radius:6px}
.prescriptions { width:100%; border-collapse:collapse;margin-top:0.5rem;}
.prescriptions th, .prescriptions td { border:1px solid #e2e8f0; padding:0.5rem; text-align:left; }
.loading { padding:1rem; color:#4a5568; }
.error { background:#fff5f5;color:#c53030;padding:0.75rem;border-radius:6px;margin-top:1rem;}
.empty { color:#718096; padding:0.75rem; }
.small { font-size:0.9rem;color:#4a5568}
button { background:#2b6cb0;color:white;border:none;padding:0.4rem 0.6rem;border-radius:6px;cursor:pointer }
</style>
