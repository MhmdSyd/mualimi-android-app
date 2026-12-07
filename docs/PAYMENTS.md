# Monthly payments

The Payments tab lists every student with the payment status of the selected month, lets the teacher record
payments, and marks a month as paid in one step. Statuses are **derived**, never stored: nothing needs to run when
the date changes.

## Rules (`domain/payment/PaymentCalculator`)

| Type | Due window of month M | Before | After the window (unpaid) |
|---|---|---|---|
| Prepaid (الدفع مقدماً) | day 1 – 5 of M | غير مستحق حالياً | متأخر (from day 6) |
| Postpaid (الدفع بنهاية الشهر) | day 25 – last day of M | غير مستحق حالياً | متأخر (from day 1 of M+1) |

Settled months are always **تم الدفع**. A month is settled when the stored status is `PAID` (the teacher's explicit
choice; keeps history stable if the fee changes later) or the recorded amount covers the student's monthly fee.
Stored `DUE` / `OVERDUE` / `PENDING` values are ignored when computing the status.

- Month lengths, leap years and the December → January transition come from `java.time` (`YearMonth`).
- "Today" is the device's local calendar date (`DateProvider`). The flow re-checks at least once a minute, so statuses
  flip at local midnight, and after a time-zone or clock change.
- Every status belongs to one **student + subscription month**. A new month never touches an older one: last month's
  unpaid record stays overdue, and the screen shows a "متأخرات من أشهر سابقة" banner with the total.
- **Students added mid-month:** months before the enrolment month do not exist for the student. A prepaid student
  added after day 5 gets 5 days from the enrolment date (capped at month end) instead of being overdue at once.
  Inactive students are hidden from a month unless they have a record there (history is never hidden).
- Students with a fee of 0 are shown as غير مستحق حالياً.

## Recording payments

| Action | Use case | Effect |
|---|---|---|
| تسجيل دفعة | `RecordPaymentUseCase` | Adds the amount to the month's record (one record per student per month), stores method and notes. PAID once the fee is covered; otherwise the status keeps following the date. |
| تم الدفع (one tap + confirm) | `MarkPaymentPaidUseCase` | Settles the month: status PAID, amount topped up to the fee, method kept (default نقداً). Works for overdue and past months. |
| إلغاء الدفع | `ClearPaymentUseCase` | Deletes the month's record (mistake correction); status follows the date again. |

Methods are stored as keys in `Payment.method` (`CASH`, `BANK_TRANSFER`, `WALLET`, `OTHER`); Arabic labels live in
`strings.xml`. Amounts are `Long` piasters; the form accepts Western or Arabic-Indic digits.

## Code map

- `domain/payment/` — `PaymentCalculator`, `PaymentUseCases.kt`, `DateProvider`, `PaymentModels.kt`
- `presentation/features/payments/` — `PaymentsViewModel`, `PaymentsScreen`
- `core/ui/PaymentStatusUi.kt` — the one mapping from state to label and colour. Reuse it (e.g. in the student list or the
  home dashboard) so statuses look identical everywhere. `core/ui/Formatters.kt` — money and Arabic dates.
- Integration: students come from `StudentRepository`, records from `PaymentRepository` (added `observeAll`); no new
  entity, table or migration. Every call is scoped by `teacher.uid`.

## Tests

`app/src/test`: `PaymentCalculatorTest` (rules, boundaries, leap years, year change, enrolment), `PaymentUseCasesTest`,
`PaymentsViewModelTest`, `DateAndMoneyTest`, plus `DatabaseTest.observeAllReturnsEveryMonthForOneTeacherOnly` (Room).
