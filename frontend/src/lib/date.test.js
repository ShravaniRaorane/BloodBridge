import { describe, expect, it } from 'vitest'
import { formatDateOnly, getLocalDateString } from './date'

describe('date-only helpers', () => {
  it('preserves calendar dates without converting them through UTC', () => {
    const localDate = new Date(2026, 11, 22, 23, 45)
    expect(getLocalDateString(localDate)).toBe('2026-12-22')
    expect(formatDateOnly('2026-12-22')).toBe(
      new Date(2026, 11, 22).toLocaleDateString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
      }),
    )
  })
})
