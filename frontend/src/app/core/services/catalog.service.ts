import { Injectable, computed, inject } from "@angular/core"
import type { Author, Book, BookView, Copy, CopyView } from "../models"
import { AuthService } from "./auth.service"
import { DatabaseStore } from "./database.store"

/** Libros, autores, géneros, ejemplares, reseñas y favoritos. */
@Injectable({ providedIn: "root" })
export class CatalogService {
  private store = inject(DatabaseStore)
  private auth = inject(AuthService)

  readonly copies = computed<CopyView[]>(() => {
    const d = this.store.db()
    return d.copies.map((copy) => {
      const lent = copy.lent
      return { ...copy, status: lent ? "Prestado" : !copy.lendable ? "Mantenimiento" : "Disponible" }
    })
  })

  readonly books = computed<BookView[]>(() => {
    const d = this.store.db()
    const copies = this.copies()
    return d.books.map((book) => {
      const own = copies.filter((c) => c.bookId === book.id)
      const free = own.filter((c) => c.status === "Disponible").length
      const reviews = d.reviews.filter((r) => r.bookId === book.id)
      return {
        ...book,
        author: book.authorIds
          .map((id) => d.authors.find((a) => a.id === id))
          .filter((a): a is Author => Boolean(a))
          .map((a) => this.authorName(a))
          .join(", "),
        genre: book.genres.join(", "),
        available: free > 0,
        copiesTotal: own.length,
        copiesFree: free,
        rating: reviews.length ? reviews.reduce((s, r) => s + r.rating, 0) / reviews.length : 0,
        reviewCount: reviews.length,
      }
    })
  })

  readonly favorites = computed(() => {
    const u = this.auth.user()
    return u ? this.store.db().favorites[u.id] || [] : []
  })

  authorName(author: Author) {
    return `${author.name} ${author.last} ${author.maternal}`.trim()
  }

  freeCopies(bookId: string) {
    return this.copies().filter((c) => c.bookId === bookId && c.status === "Disponible")
  }

  toggleFavorite(bookId: string) {
    return this.store.send(this.favorites().includes(bookId) ? "DELETE" : "POST", "favoritos", { bookId })
  }
  addReview(bookId: string, rating: number, comment: string) {
    const exists = this.store.db().reviews.some(r => r.userId === this.auth.user()?.id && r.bookId === bookId)
    return this.store.send(exists ? "PUT" : "POST", "resenas", { bookId, rating, comment })
  }
  deleteReview(id: string) {
    const [userId, bookId] = id.split("/")
    return this.store.send("DELETE", "resenas", { userId, bookId })
  }
  saveBook(book: Partial<Book>) { return this.store.send(book.id ? "PUT" : "POST", "admin/libros", book) }
  toggleBook(id: string) {
    return this.store.send("PUT", "admin/libros/estado", { id, active: !this.books().find(b => b.id === id)?.active })
  }
  saveAuthor(author: Partial<Author>) { return this.store.send(author.id ? "PUT" : "POST", "admin/autores", author) }
  toggleAuthor(id: string) {
    return this.store.send("PUT", "admin/autores/estado", { id, active: !this.store.db().authors.find(a => a.id === id)?.active })
  }
  saveCopy(copy: Partial<Copy>) { return this.store.send(copy.number ? "PUT" : "POST", "admin/ejemplares", copy) }
  removeCopy(bookId: string, number: number) { return this.store.send("DELETE", "admin/ejemplares", { bookId, number }) }
  saveGenre(name: string, id?: number) { return this.store.send(id ? "PUT" : "POST", "admin/generos", { id, name }) }
  deleteGenre(id: number) { return this.store.send("DELETE", "admin/generos", { id }) }
}
