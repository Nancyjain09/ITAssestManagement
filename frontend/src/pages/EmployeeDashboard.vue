<template>
  <div class="dashboard">
    <h1>👤 Employee Dashboard</h1>
    <p>Welcome Employee! You can search and borrow assets here.</p>

    <div class="actions">
      <button class="logout" @click="logout">Logout</button>
    </div>

    <!-- My Assigned Assets -->
    <section class="card">
      <h2>💼 My Assigned Assets</h2>
      <div v-if="loading.assigned">Loading assigned assets…</div>
      <div v-else-if="assignedAssets.length === 0">No assets assigned.</div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Type</th>
              <th>Make/Model</th>
              <th>Serial</th>
              <th>Assigned At</th>
              <th>Return</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="a in assignedAssets" :key="a.id">
              <td>{{ a.id }}</td>
              <td>{{ a.assetType }}</td>
              <td>{{ a.manufacturer }} / {{ a.model }}</td>
              <td>{{ a.serialNumber }}</td>
              <td>{{ a.assignedAt || '-' }}</td>
              <td>
                <button class="warn" @click="returnAsset(a)">Return</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Request Asset -->
    <section class="card">
      <h2>📝 Request an Asset</h2>
      <form class="form-row" @submit.prevent="submitRequest">
        <label>
          Asset Type
          <select v-model="requestForm.assetType" required>
            <option disabled value="">Select type</option>
            <option v-for="t in TYPES" :key="t" :value="t">{{ t }}</option>
          </select>
        </label>
        <label class="flex-1">
          Justification
          <input v-model.trim="requestForm.justification" placeholder="Why do you need it?" required />
        </label>
        <button class="primary" type="submit" :disabled="loading.requesting">Request</button>
      </form>
      <p class="hint">Justification is mandatory. Clear error messages will appear if something is invalid.</p>
    </section>

    <!-- My Requests -->
    <section class="card">
      <h2>📄 My Requests</h2>
      <div v-if="loading.myRequests">Loading your requests…</div>
      <div v-else-if="myRequests.length === 0">You have not submitted any requests yet.</div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Type</th>
              <th>Justification</th>
              <th>Status</th>
              <th>Admin Note</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in myRequests" :key="r.id">
              <td>{{ r.id }}</td>
              <td>{{ r.assetType }}</td>
              <td class="wrap">{{ r.justification }}</td>
              <td><b>{{ r.status }}</b></td>
              <td>{{ r.adminNote || '-' }}</td>
              <td>
                <button
                  v-if="r.status === 'PENDING'"
                  class="warn"
                  @click="cancelMyRequest(r)"
                >
                  Cancel
                </button>
                <span v-else class="muted">-</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Report Issue (for an assigned asset) -->
    <section class="card">
      <h2>🐞 Report an Issue</h2>
      <div v-if="assignedAssets.length === 0">No assigned assets to report issues for.</div>
      <form v-else class="form-row" @submit.prevent="reportIssue">
        <label>
          Asset
          <select v-model.number="issueForm.assetId" required>
            <option disabled value="">Select asset</option>
            <option v-for="a in assignedAssets" :key="a.id" :value="a.id">
              #{{ a.id }} - {{ a.assetType }} ({{ a.serialNumber }})
            </option>
          </select>
        </label>
        <label>
          Type
          <select v-model="issueForm.issueType" required>
            <option disabled value="">Select type</option>
            <option v-for="t in ISSUE_TYPES" :key="t" :value="t">{{ t }}</option>
          </select>
        </label>
        <label>
          Urgency
          <select v-model="issueForm.urgency" required>
            <option disabled value="">Select urgency</option>
            <option v-for="u in URGENCIES" :key="u" :value="u">{{ u }}</option>
          </select>
        </label>
        <label class="flex-2">
          Description
          <input v-model.trim="issueForm.description" placeholder="Describe the problem" required />
        </label>
        <button class="primary" type="submit" :disabled="loading.reporting">Report</button>
      </form>
      <p class="hint">You can only report issues for assets currently assigned to you.</p>
    </section>

    <!-- Browse Available (optional quick peek) -->
    <section class="card">
      <h2>🔎 Browse Available by Type (optional)</h2>
      <div class="form-row">
        <label>
          Type
          <select v-model="browse.type">
            <option disabled value="">Select type</option>
            <option v-for="t in TYPES" :key="t" :value="t">{{ t }}</option>
          </select>
        </label>
        <button @click="loadAvailableByType" :disabled="!browse.type">Load</button>
      </div>
      <div v-if="loading.available">Loading available assets…</div>
      <div v-else-if="availableByType.length === 0 && browse.type">No available {{ browse.type }} assets.</div>
      <div v-else-if="availableByType.length" class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Make/Model</th>
              <th>Serial</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="a in availableByType" :key="a.id">
              <td>{{ a.id }}</td>
              <td>{{ a.manufacturer }} / {{ a.model }}</td>
              <td>{{ a.serialNumber }}</td>
              <td>{{ a.status }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

  </div>
</template>

<script>
import API from "../api/api";

// Decode JWT payload to get email (subject)
function decodeJwtPayload(token) {
  try {
    const payload = token.split(".")[1];
    const json = atob(payload.replace(/-/g, "+").replace(/_/g, "/"));
    return JSON.parse(json);
  } catch (e) {
    console.error("Failed to decode JWT", e);
    return {};
  }
}

export default {
  name: "EmployeeDashboard",
  data() {
    return {
      myId: null,
      assignedAssets: [],
      myRequests: [],
      availableByType: [],
      requestForm: { assetType: "", justification: "" },
      issueForm: { assetId: "", issueType: "", urgency: "", description: "" },
      browse: { type: "" },
      loading: { assigned: false, myRequests: false, requesting: false, reporting: false, available: false },
      TYPES: ["LAPTOP", "DESKTOP", "SERVER", "MONITOR", "SOFTWARE", "OTHER"],
      ISSUE_TYPES: ["HARDWARE", "SOFTWARE", "PERFORMANCE", "OTHER"],
      URGENCIES: ["LOW", "MEDIUM", "HIGH"],
    };
  },
  methods: {
    // keep your logout working as-is
    logout() {
      localStorage.removeItem("token");
      localStorage.removeItem("role");
      this.$router.push("/login");
    },

    extractMsg(err, fallback) {
      try {
        const m = err?.response?.data;
        if (typeof m === "string") return m;
        if (m?.error) return m.error;
      } catch {}
      return fallback || "Something went wrong";
    },

    async resolveMyId() {
      if (this.myId) return this.myId;
      const token = localStorage.getItem("token");
      if (!token) return null;
      const payload = decodeJwtPayload(token);
      const email = payload?.email || payload?.sub;
      if (!email) return null;

      try {
        const res = await API.get(`/api/users/by-email`, { params: { email } });
        this.myId = res.data.id;
        return this.myId;
      } catch (e) {
        console.error("Failed to resolve user id", e);
        return null;
      }
    },

    // ----- Loads -----
    async loadAssignedAssets() {
      this.loading.assigned = true;
      try {
        const myId = await this.resolveMyId();
        if (!myId) throw new Error("Cannot determine user id");
        const res = await API.get(`/api/assets/assigned/${myId}`);
        this.assignedAssets = res.data || [];
      } catch (e) {
        console.error("Failed to load assigned assets", e);
        alert(this.extractMsg(e, "Failed to load assigned assets"));
      } finally {
        this.loading.assigned = false;
      }
    },

    async loadMyRequests() {
      this.loading.myRequests = true;
      try {
        const myId = await this.resolveMyId();
        if (!myId) throw new Error("Cannot determine user id");
        const res = await API.get(`/api/requests/my`, { params: { requesterId: myId } });
        this.myRequests = res.data || [];
      } catch (e) {
        console.error("Failed to load my requests", e);
        alert(this.extractMsg(e, "Failed to load my requests"));
      } finally {
        this.loading.myRequests = false;
      }
    },

    // ----- Actions -----
    async submitRequest() {
      if (!this.requestForm.assetType || !this.requestForm.justification?.trim()) {
        alert("Asset type and justification are required.");
        return;
      }
      this.loading.requesting = true;
      try {
        const myId = await this.resolveMyId();
        if (!myId) throw new Error("Cannot determine user id");
        await API.post(`/api/requests`, {
          requesterId: myId,
          assetType: this.requestForm.assetType,
          justification: this.requestForm.justification.trim(),
        });
        this.requestForm.justification = "";
        await this.loadMyRequests();
        alert("Request submitted.");
      } catch (e) {
        console.error("Submit request failed", e);
        alert(this.extractMsg(e, "Failed to submit request"));
      } finally {
        this.loading.requesting = false;
      }
    },

    async cancelMyRequest(r) {
      try {
        const myId = await this.resolveMyId();
        if (!myId) throw new Error("Cannot determine user id");
        if (!confirm(`Cancel request #${r.id}?`)) return;
        await API.post(`/api/requests/${r.id}/cancel`, null, { params: { requesterId: myId } });
        await this.loadMyRequests();
        alert("Request cancelled.");
      } catch (e) {
        console.error("Cancel failed", e);
        alert(this.extractMsg(e, "Failed to cancel request"));
      }
    },

    async returnAsset(a) {
      try {
        const note = prompt("Return note [optional]:", "Returned by employee");
        await API.post(`/api/assets/${a.id}/return`, null, { params: { note: note || "" } });
        await this.loadAssignedAssets();
        alert("Asset returned.");
      } catch (e) {
        console.error("Return failed", e);
        alert(this.extractMsg(e, "Failed to return asset"));
      }
    },

    async reportIssue() {
      if (!this.issueForm.assetId || !this.issueForm.issueType || !this.issueForm.urgency || !this.issueForm.description?.trim()) {
        alert("All fields are required to report an issue.");
        return;
      }
      this.loading.reporting = true;
      try {
        const myId = await this.resolveMyId();
        if (!myId) throw new Error("Cannot determine user id");
        await API.post(`/api/issues`, {
          assetId: this.issueForm.assetId,
          reporterId: myId,
          issueType: this.issueForm.issueType,
          urgency: this.issueForm.urgency,
          description: this.issueForm.description.trim(),
        });
        // reset minimal fields
        this.issueForm.description = "";
        alert("Issue reported.");
      } catch (e) {
        console.error("Report issue failed", e);
        alert(this.extractMsg(e, "Failed to report issue"));
      } finally {
        this.loading.reporting = false;
      }
    },

    async loadAvailableByType() {
      if (!this.browse.type) return;
      this.loading.available = true;
      try {
        const res = await API.get(`/api/assets/available`, { params: { type: this.browse.type } });
        this.availableByType = res.data || [];
      } catch (e) {
        console.error("Failed to load available by type", e);
        alert(this.extractMsg(e, "Failed to load available assets"));
      } finally {
        this.loading.available = false;
      }
    },
  },

  async mounted() {
    await this.loadAssignedAssets();
    await this.loadMyRequests();
  },
};
</script>

<style scoped>
.dashboard { padding: 16px; }
.actions { margin: 8px 0 16px; }
button { margin-right: 8px; padding: 6px 10px; cursor: pointer; }
.logout { background: #f44336; color: #fff; }
.primary { background: #1976d2; color: #fff; }
.warn { background: #ef6c00; color: #fff; }
.muted { color: #777; }

.card {
  border: 1px solid #ddd;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 16px;
  background: #fff;
}

.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; }
th, td { padding: 8px; border-bottom: 1px solid #eee; text-align: left; }
td.wrap { white-space: normal; word-break: break-word; }

.form-row {
  display: flex; gap: 12px; align-items: center; flex-wrap: wrap;
  margin-top: 8px;
}
label { display: flex; flex-direction: column; gap: 6px; font-size: 14px; }
.flex-1 { flex: 1 1 220px; }
.flex-2 { flex: 2 1 320px; }
.hint { color: #666; margin-top: 8px; }
</style>
