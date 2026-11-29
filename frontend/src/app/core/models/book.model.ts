export type Book = {
  id: string
  title: string
  authorIds: string[]
  genres: string[]
  language: string
  year: number
  isbn: string
  publisher: string
  color: string
  description: string
  image: string
  active: boolean
}

export type Copy = {
  bookId: string
  number: number
  code: string
  location: string
  condition: string
  lendable: boolean
  lent: boolean
}
