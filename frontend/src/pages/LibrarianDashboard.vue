<template>
  <div class="dashboard p-6">
    <h1 class="text-2xl font-bold mb-4">📚 Librarian Dashboard</h1>
    <button @click="logout" class="mb-4 px-4 py-2 bg-red-500 text-white rounded">Logout</button>

    <!-- Search & Filter -->
    <div class="flex gap-4 mb-6">
      <input
        v-model="searchQuery"
        type="text"
        placeholder="Search by title, author, or ISBN"
        class="border p-2 rounded flex-1"
        @keyup.enter="searchBooks"
      />
      <select v-model="availability" @change="filterBooks" class="border p-2 rounded">
        <option value="all">All</option>
        <option value="available">Available</option>
        <option value="borrowed">All Borrowed</option>
      </select>
      <button @click="searchBooks" class="px-4 py-2 bg-blue-500 text-white rounded">Search</button>
      <button @click="fetchBooks" class="px-4 py-2 bg-gray-500 text-white rounded">Reset</button>
    </div>

    <!-- Add Book Form -->
    <div class="mb-6 p-4 border rounded shadow">
      <h2 class="text-xl font-semibold mb-2">Add New Book</h2>
      <form @submit.prevent="addBook">
        <div class="mb-2">
          <input v-model="newBook.title" type="text" placeholder="Title" required class="border p-2 rounded w-full"/>
        </div>
        <div class="mb-2">
          <input v-model="newBook.author" type="text" placeholder="Author" required class="border p-2 rounded w-full"/>
        </div>
        <div class="mb-2">
          <input v-model="newBook.isbn" type="text" placeholder="ISBN" required class="border p-2 rounded w-full"/>
        </div>
        <div class="mb-2">
          <input v-model.number="newBook.totalCopies" type="number" min="1" placeholder="Total Copies" required class="border p-2 rounded w-full"/>
        </div>
        <button type="submit" class="px-4 py-2 bg-blue-500 text-white rounded">Add Book</button>
      </form>
    </div>

    <!-- Book List -->
    <div>
      <h2 class="text-xl font-semibold mb-2">Book List</h2>
      <table class="w-full border-collapse border">
        <thead>
          <tr class="bg-gray-200">
            <th class="border px-2 py-1">Title</th>
            <th class="border px-2 py-1">Author</th>
            <th class="border px-2 py-1">ISBN</th>
            <th class="border px-2 py-1">Total Copies</th>
            <th class="border px-2 py-1">Available Copies</th>
            <th class="border px-2 py-1">Actions</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="book in books" :key="book.id">
            <td class="border px-2 py-1">{{ book.title }}</td>
            <td class="border px-2 py-1">{{ book.author }}</td>
            <td class="border px-2 py-1">{{ book.isbn }}</td>
            <td class="border px-2 py-1">{{ book.totalCopies }}</td>
            <td class="border px-2 py-1">{{ book.availableCopies }}</td>
            <td class="border px-2 py-1 flex gap-2">
              <button @click="editBook(book)" class="px-2 py-1 bg-yellow-400 text-white rounded">Edit</button>
              <button @click="deleteBook(book.id)" class="px-2 py-1 bg-red-500 text-white rounded">Delete</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- Edit Book Modal -->
    <div v-if="editingBook" class="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center">
      <div class="bg-white p-6 rounded shadow w-96">
        <h2 class="text-xl font-semibold mb-2">Edit Book</h2>
        <form @submit.prevent="updateBook">
          <div class="mb-2">
            <input v-model="editingBook.title" type="text" placeholder="Title" required class="border p-2 rounded w-full"/>
          </div>
          <div class="mb-2">
            <input v-model="editingBook.author" type="text" placeholder="Author" required class="border p-2 rounded w-full"/>
          </div>
          <div class="mb-2">
            <input v-model.number="editingBook.totalCopies" type="number" min="1" placeholder="Total Copies" required class="border p-2 rounded w-full"/>
          </div>
          <div class="flex justify-end gap-2">
            <button type="button" @click="editingBook=null" class="px-4 py-2 bg-gray-400 text-white rounded">Cancel</button>
            <button type="submit" class="px-4 py-2 bg-blue-500 text-white rounded">Save</button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script>
import API from "../api/api.js";

export default {
  data() {
    return {
      books: [],
      newBook: {
        title: "",
        author: "",
        isbn: "",
        totalCopies: 1
      },
      editingBook: null,
      searchQuery: "",
      availability: "all"
    };
  },
  mounted() {
    this.fetchBooks();
  },
  methods: {
    async fetchBooks() {
      try {
        const res = await API.get("/api/books");
        this.books = res.data;
      } catch (err) {
        console.error(err);
      }
    },
    async addBook() {
      try {
        const res = await API.post("/api/books", this.newBook);
        this.books.push(res.data);
        this.newBook = { title: "", author: "", isbn: "", totalCopies: 1 };
        alert("Book added successfully!");
      } catch (err) {
        alert(err.response?.data?.message || "Failed to add book");
      }
    },
    editBook(book) {
      this.editingBook = { ...book };
    },
    async updateBook() {
      try {
        const res = await API.put(`/api/books/${this.editingBook.id}`, this.editingBook);
        const index = this.books.findIndex(b => b.id === res.data.id);
        this.books[index] = res.data;
        this.editingBook = null;
        alert("Book updated successfully!");
      } catch (err) {
        alert(err.response?.data?.message || "Failed to update book");
      }
    },
    async deleteBook(id) {
      if (!confirm("Are you sure you want to delete this book?")) return;
      try {
        await API.delete(`/api/books/${id}`);
        this.books = this.books.filter(b => b.id !== id);
        alert("Book deleted successfully!");
      } catch (err) {
        alert(err.response?.data?.message || "Failed to delete book");
      }
    },
    async searchBooks() {
      if (!this.searchQuery) {
        this.fetchBooks();
        return;
      }
      try {
        const res = await API.get("/api/books/search", {
          params: {
            title: this.searchQuery,
            author: this.searchQuery,
            isbn: this.searchQuery
          }
        });
        this.books = res.data;
      } catch (err) {
        console.error(err);
        alert("Search failed");
      }
    },
    async filterBooks() {
      try {
        const res = await API.get("/api/books");
        if (this.availability === "available") {
          this.books = res.data.filter(b => b.availableCopies > 0);
        } else if (this.availability === "borrowed") {
          this.books = res.data.filter(b => b.availableCopies === 0);
        } else {
          this.books = res.data;
        }
      } catch (err) {
        console.error(err);
      }
    },
    logout() {
      localStorage.removeItem("token");
      localStorage.removeItem("role");
      this.$router.push("/login");
    }
  }
};
</script>

<style scoped>
.dashboard table th, .dashboard table td {
  text-align: left;
}
</style>
