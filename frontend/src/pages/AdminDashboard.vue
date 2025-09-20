<!-- src/pages/AdminDashboard.vue -->
<template>
  <div class="dashboard">
    <h1>📚 ADMIN Dashboard</h1>
    <p>Welcome ADMINISTRATOR! You can manage ASSETS here.</p>

    <!-- Top actions -->
    <div class="actions">
      <button @click="goToReports">VIEW REPORT</button>
      <button class="logout" @click="logout">Logout</button>
    </div>

    <!-- Inventory summary -->
    <section class="card">
      <h2>📦 Inventory Summary</h2>
      <div class="stats" v-if="!loading.assets">
        <div class="stat"><div class="n">{{ counts.total }}</div><div class="l">Total</div></div>
        <div class="stat"><div class="n">{{ counts.AVAILABLE }}</div><div class="l">Available</div></div>
        <div class="stat"><div class="n">{{ counts.ASSIGNED }}</div><div class="l">Assigned</div></div>
        <div class="stat"><div class="n">{{ counts.IN_REPAIR }}</div><div class="l">In Repair</div></div>
        <div class="stat"><div class="n">{{ counts.RETIRED }}</div><div class="l">Retired</div></div>
      </div>
      <div v-else>Loading assets…</div>
    </section>

    <!-- Assets Manager -->
    <section class="card">
      <div class="row">
        <h2>🧰 Assets Manager</h2>
        <div class="row-right">
          <label>Status:
            <select v-model="filters.status">
              <option value="">All</option>
              <option v-for="s in STATUSES" :key="s" :value="s">{{ s }}</option>
            </select>
          </label>
          <label>Type:
            <select v-model="filters.type">
              <option value="">All</option>
              <option v-for="t in TYPES" :key="t" :value="t">{{ t }}</option>
            </select>
          </label>
          <button class="primary" @click="onCreateAsset">+ Create Asset</button>
        </div>
      </div>

      <div v-if="loading.assetsTable">Loading assets…</div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Type</th>
              <th>Make/Model</th>
              <th>Serial</th>
              <th>Status</th>
              <th>Assigned To</th>
              <th>Purchase</th>
              <th>Warranty</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="a in filteredAssets" :key="a.id">
              <td>{{ a.id }}</td>
              <td>{{ a.assetType }}</td>
              <td>{{ a.manufacturer }} / {{ a.model }}</td>
              <td>{{ a.serialNumber }}</td>
              <td><b>{{ a.status }}</b></td>
              <td>{{ a.assignedTo ? (a.assignedTo.name || a.assignedTo.email) : '-' }}</td>
              <td>{{ a.purchaseDate }}</td>
              <td>{{ a.warrantyExpiry || '-' }}</td>
              <td class="actions-cell">
                <button @click="onEditAsset(a)">Edit</button>
                <button class="warn" @click="onDeleteAsset(a)">Delete</button>

                <template v-if="a.status === 'AVAILABLE'">
                  <button class="primary" @click="onAssign(a)">Assign</button>
                  <button @click="onMarkInRepair(a)">In Repair</button>
                  <button @click="onRetire(a)">Retire</button>
                </template>

                <template v-else-if="a.status === 'ASSIGNED'">
                  <button class="primary" @click="onReturn(a)">Mark Returned</button>
                  <button @click="onMarkInRepair(a)">In Repair</button>
                </template>

                <template v-else-if="a.status === 'IN_REPAIR'">
                  <button class="primary" @click="onMarkRepaired(a)">Repaired</button>
                  <button @click="onRetire(a)">Retire</button>
                </template>

                <template v-else-if="a.status === 'RETIRED'">
                  <span class="muted">No actions</span>
                </template>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="filteredAssets.length === 0" class="empty">No assets found with current filter.</div>
      </div>
    </section>

    <!-- Pending requests queue -->
    <section class="card">
      <h2>📝 Pending Requests</h2>
      <div v-if="loading.requests">Loading pending requests…</div>
      <div v-else-if="pendingRequests.length === 0">No pending requests.</div>
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Requester</th>
              <th>Type</th>
              <th>Justification</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in pendingRequests" :key="r.id">
              <td>{{ r.id }}</td>
              <td>{{ safeUser(r.requester) }}</td>
              <td>{{ r.assetType }}</td>
              <td class="wrap">{{ r.justification }}</td>
              <td class="actions-cell">
                <button @click="onApprove(r)">Approve</button>
                <button class="warn" @click="onReject(r)">Reject</button>
                <button class="primary" @click="onFulfill(r)">Fulfill</button>
                <button class="ghost" @click="onAutoFulfill(r)">Auto-Fulfill</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

  </div>
</template>

<script>
import API from "../api/api"; // axios instance with token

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
  name: "AdminDashboard",
  data() {
    return {
      adminId: null,
      assets: [],
      counts: { total: 0, AVAILABLE: 0, ASSIGNED: 0, IN_REPAIR: 0, RETIRED: 0 },
      pendingRequests: [],
      filters: { status: "", type: "" },
      loading: { assets: false, assetsTable: false, requests: false },
      STATUSES: ["AVAILABLE", "ASSIGNED", "IN_REPAIR", "RETIRED"],
      TYPES: ["LAPTOP", "DESKTOP", "SERVER", "MONITOR", "SOFTWARE", "OTHER"],
    };
  },
  computed: {
    filteredAssets() {
      return this.assets.filter((a) => {
        const okS = this.filters.status ? a.status === this.filters.status : true;
        const okT = this.filters.type ? a.assetType === this.filters.type : true;
        return okS && okT;
      });
    },
  },
  methods: {
    // ------- basics (kept) -------
    goToReports() { this.$router.push("/admin-reports"); },
    logout() { localStorage.removeItem("token"); localStorage.removeItem("role"); this.$router.push("/login"); },

    // ------- helpers -------
    async resolveAdminIdFromToken() {
      if (this.adminId) return this.adminId;
      const token = localStorage.getItem("token");
      if (!token) return null;
      const payload = decodeJwtPayload(token);
      const email = payload?.email || payload?.sub;
      if (!email) return null;
      try {
        const res = await API.get(`/api/users/by-email`, { params: { email } });
        this.adminId = res.data.id;
        return this.adminId;
      } catch (e) {
        console.error("Failed to resolve admin id", e);
        return null;
      }
    },
    extractMsg(err, fallback) {
      try {
        const m = err?.response?.data;
        if (typeof m === "string") return m;
        if (m?.error) return m.error;
      } catch {}
      return fallback || "Something went wrong";
    },
    safeUser(u) {
      if (!u) return "-";
      if (typeof u === "string") return u;
      return `${u.name || "User"} (${u.email || "email?"})`;
    },

    // ------- data loads -------
    async loadAssets() {
      this.loading.assets = true;
      this.loading.assetsTable = true;
      try {
        const res = await API.get(`/api/assets`);
        this.assets = res.data || [];
        const c = { AVAILABLE: 0, ASSIGNED: 0, IN_REPAIR: 0, RETIRED: 0 };
        for (const a of this.assets) if (c[a.status] !== undefined) c[a.status] += 1;
        this.counts = { total: this.assets.length, ...c };
      } catch (e) {
        console.error("Failed to load assets", e);
        alert(this.extractMsg(e, "Failed to load assets"));
      } finally {
        this.loading.assets = false;
        this.loading.assetsTable = false;
      }
    },
    async loadPendingRequests() {
      this.loading.requests = true;
      try {
        const adminId = await this.resolveAdminIdFromToken();
        if (!adminId) throw new Error("Cannot determine admin id");
        const res = await API.get(`/api/requests/pending`, { params: { adminId } });
        this.pendingRequests = res.data || [];
      } catch (e) {
        console.error("Failed to load pending requests", e);
        alert(this.extractMsg(e, "Failed to load pending requests"));
      } finally {
        this.loading.requests = false;
      }
    },

    // ------- assets: CRUD + lifecycle -------
    async onCreateAsset() {
      try {
        const type = prompt("Asset Type (LAPTOP/DESKTOP/SERVER/MONITOR/SOFTWARE/OTHER):");
        if (!type) return;
        if (!this.TYPES.includes(type.toUpperCase())) { alert("Invalid asset type"); return; }

        const manufacturer = prompt("Manufacturer:");
        const model = prompt("Model:");
        const serialNumber = prompt("Serial Number (unique):");
        const purchaseDate = prompt("Purchase Date (YYYY-MM-DD):");
        const warrantyExpiry = prompt("Warranty Expiry (YYYY-MM-DD) [optional]:");
        const notes = prompt("Notes [optional]:");

        if (!manufacturer || !model || !serialNumber || !purchaseDate) {
          alert("Please fill all mandatory fields.");
          return;
        }

        await API.post(`/api/assets`, {
          assetType: type.toUpperCase(),
          manufacturer, model, serialNumber,
          purchaseDate, warrantyExpiry: warrantyExpiry || null,
          notes
        });
        await this.loadAssets();
        alert("Asset created.");
      } catch (e) {
        console.error("Create asset failed", e);
        alert(this.extractMsg(e, "Create asset failed"));
      }
    },
    async onEditAsset(a) {
      try {
        const manufacturer = prompt("Manufacturer:", a.manufacturer || "");
        const model = prompt("Model:", a.model || "");
        const serialNumber = prompt("Serial Number:", a.serialNumber || "");
        const notes = prompt("Notes:", a.notes || "");

        if (!manufacturer || !model || !serialNumber) {
          alert("Manufacturer, Model and Serial are required");
          return;
        }

        await API.put(`/api/assets/${a.id}`, {
          manufacturer, model, serialNumber, notes
        });
        await this.loadAssets();
        alert("Asset updated.");
      } catch (e) {
        console.error("Edit asset failed", e);
        alert(this.extractMsg(e, "Edit asset failed"));
      }
    },
    async onDeleteAsset(a) {
      try {
        if (!confirm(`Delete asset #${a.id} (serial ${a.serialNumber})?`)) return;
        await API.delete(`/api/assets/${a.id}`);
        await this.loadAssets();
        alert("Asset deleted.");
      } catch (e) {
        console.error("Delete asset failed", e);
        alert(this.extractMsg(e, "Delete asset failed"));
      }
    },

    // ------- assets: assignment / returns -------
    async onAssign(a) {
      try {
        const userId = prompt(`Assign asset #${a.id} to userId:`);
        if (!userId) return;
        await API.post(`/api/assets/${a.id}/assign`, null, { params: { userId } });
        await this.loadAssets();
        alert("Asset assigned.");
      } catch (e) {
        console.error("Assign failed", e);
        alert(this.extractMsg(e, "Assign failed"));
      }
    },
    async onReturn(a) {
      try {
        const note = prompt("Return note [optional]:", "Returned in good condition");
        await API.post(`/api/assets/${a.id}/return`, null, { params: { note: note || "" } });
        await this.loadAssets();
        alert("Asset returned to inventory.");
      } catch (e) {
        console.error("Return failed", e);
        alert(this.extractMsg(e, "Return failed"));
      }
    },

    // ------- assets: lifecycle -------
    async onMarkInRepair(a) {
      try {
        const note = prompt("Maintenance note [optional]:", "Sending for repair");
        await API.post(`/api/assets/${a.id}/in-repair`, null, { params: { note: note || "" } });
        await this.loadAssets();
        alert("Asset marked IN_REPAIR.");
      } catch (e) {
        console.error("Mark in repair failed", e);
        alert(this.extractMsg(e, "Mark in repair failed"));
      }
    },
    async onMarkRepaired(a) {
      try {
        const note = prompt("Repair note [optional]:", "Repaired and tested");
        await API.post(`/api/assets/${a.id}/repaired`, null, { params: { note: note || "" } });
        await this.loadAssets();
        alert("Asset marked AVAILABLE.");
      } catch (e) {
        console.error("Mark repaired failed", e);
        alert(this.extractMsg(e, "Mark repaired failed"));
      }
    },
    async onRetire(a) {
      try {
        const note = prompt("Retire note [optional]:", "Outdated hardware");
        await API.post(`/api/assets/${a.id}/retire`, null, { params: { note: note || "" } });
        await this.loadAssets();
        alert("Asset retired.");
      } catch (e) {
        console.error("Retire failed", e);
        alert(this.extractMsg(e, "Retire failed"));
      }
    },

    // ------- requests (kept) -------
    async onApprove(req) {
      try {
        const adminId = await this.resolveAdminIdFromToken();
        if (!adminId) throw new Error("Cannot determine admin id");
        const note = prompt(`Approve request #${req.id}? Optional note:`, "Approved");
        await API.post(`/api/requests/${req.id}/approve`, null, { params: { adminId, note: note || "" } });
        await this.loadPendingRequests();
        alert("Approved.");
      } catch (e) {
        console.error("Approve failed", e);
        alert(this.extractMsg(e, "Approve failed"));
      }
    },
    async onReject(req) {
      try {
        const adminId = await this.resolveAdminIdFromToken();
        if (!adminId) throw new Error("Cannot determine admin id");
        const reason = prompt(`Reject request #${req.id}. Enter reason:`);
        if (!reason || !reason.trim()) return;
        await API.post(`/api/requests/${req.id}/reject`, null, { params: { adminId, reason } });
        await this.loadPendingRequests();
        alert("Rejected.");
      } catch (e) {
        console.error("Reject failed", e);
        alert(this.extractMsg(e, "Reject failed"));
      }
    },
    async onFulfill(req) {
      try {
        const adminId = await this.resolveAdminIdFromToken();
        if (!adminId) throw new Error("Cannot determine admin id");
        const assetId = prompt(
          `Fulfill request #${req.id} (type: ${req.assetType}). Enter AVAILABLE asset ID to assign:`
        );
        if (!assetId) return;
        await API.post(`/api/requests/${req.id}/fulfill`, null, { params: { adminId, assetId } });
        await Promise.all([this.loadAssets(), this.loadPendingRequests()]);
        alert("Fulfilled and asset assigned.");
      } catch (e) {
        console.error("Fulfill failed", e);
        alert(this.extractMsg(e, "Fulfill failed"));
      }
    },
    async onAutoFulfill(req) {
      try {
        const adminId = await this.resolveAdminIdFromToken();
        if (!adminId) throw new Error("Cannot determine admin id");
        const avail = await API.get(`/api/assets/available`, { params: { type: req.assetType } });
        const list = avail.data || [];
        if (list.length === 0) { alert(`No AVAILABLE ${req.assetType} assets.`); return; }
        const assetId = list[0].id;
        const confirm = window.confirm(`Auto-assign ${req.assetType} asset #${assetId} to requester?`);
        if (!confirm) return;
        await API.post(`/api/requests/${req.id}/fulfill`, null, { params: { adminId, assetId } });
        await Promise.all([this.loadAssets(), this.loadPendingRequests()]);
        alert(`Fulfilled with asset #${assetId}.`);
      } catch (e) {
        console.error("Auto-fulfill failed", e);
        alert(this.extractMsg(e, "Auto-fulfill failed"));
      }
    },
  },

  async mounted() {
    await this.loadAssets();
    await this.loadPendingRequests();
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
.ghost { background: transparent; border: 1px solid #999; }
.muted { color: #777; }

.card {
  border: 1px solid #ddd;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 16px;
  background: #fff;
}
.stats {
  display: grid;
  grid-template-columns: repeat(5, minmax(90px, 1fr));
  gap: 12px;
}
.stat {
  border: 1px solid #eee;
  border-radius: 8px;
  padding: 8px;
  text-align: center;
}
.stat .n { font-weight: 700; font-size: 18px; }
.stat .l { color: #666; font-size: 12px; }

.row { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.row-right { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
label select { margin-left: 6px; }
.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; }
th, td { padding: 8px; border-bottom: 1px solid #eee; text-align: left; }
td.wrap { white-space: normal; word-break: break-word; }
.actions-cell button { margin: 2px 6px 2px 0; }
.empty { margin-top: 8px; color: #666; }
</style>
