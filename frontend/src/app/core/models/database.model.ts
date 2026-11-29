import type { Account } from "./account.model"
import type { Author } from "./author.model"
import type { Book, Copy } from "./book.model"
import type { Circle, Enrollment } from "./circle.model"
import type { Genre } from "./genre.model"
import type { Loan, LoanRequest } from "./loan.model"
import type { Review } from "./review.model"

/** Datos visibles para la sesión actual. */
export type Reference = { id: number; name: string; code?: string; lendable?: boolean }
export type Credit = { bookId: string; authorId: string; typeId: number }

export type Database = {
  books: Book[]
  authors: Author[]
  copies: Copy[]
  accounts: Account[]
  requests: LoanRequest[]
  loans: Loan[]
  circles: Circle[]
  enrollments: Enrollment[]
  reviews: Review[]
  genres: Genre[]
  favorites: Record<string, string[]>
  conditions: Reference[]
  roles: Reference[]
  loanStates: Reference[]
  participations: Reference[]
  credits: Credit[]
  countries: Reference[]
  userId: string | null
}
