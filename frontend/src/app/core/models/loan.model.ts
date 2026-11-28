export type LoanRequest = {
  id: string
  userId: string
  bookId: string
  date: string
  status: "Pendiente" | "Aprobada" | "Rechazada" | "Cancelada"
  answered: string
  notes: string
}

export type Loan = {
  id: string
  userId: string
  bookId: string
  copy: number
  date: string
  renewable: boolean
  due: string
  returned: string
  requestId: string | null
}
