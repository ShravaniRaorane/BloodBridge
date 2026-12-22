import { describe, expect, it } from 'vitest'
import { validateBloodRequest, validateCredentials, validateDonor, validateMatchSearch, validateProfile } from './validation'

const validRequest = {
  patientName: 'A Patient', bloodGroup: 'O+', unitsRequired: '2', hospitalName: 'City Hospital',
  hospitalAddress: '10 Main Street', city: 'Springfield', locality: '', contactPerson: 'Alex',
  contactNumber: '+1 555 0100', urgency: 'urgent', requiredDate: '2027-01-02',
  additionalDetails: '', consentGiven: true, latitude: '', longitude: '', radiusKm: '10',
}

describe('blood request validation', () => {
  it('accepts a request within the backend constraints', () => {
    expect(validateBloodRequest(validRequest, '2027-01-01')).toEqual({})
  })

  it('rejects invalid quantities, phone formats, dates and missing consent', () => {
    const errors = validateBloodRequest({
      ...validRequest, unitsRequired: '21', contactNumber: 'abc', requiredDate: '2026-12-31', consentGiven: false,
    }, '2027-01-01')
    expect(errors).toHaveProperty('unitsRequired')
    expect(errors).toHaveProperty('contactNumber')
    expect(errors).toHaveProperty('requiredDate')
    expect(errors).toHaveProperty('consentGiven')
  })

  it('validates optional coordinates and matching radius', () => {
    const errors = validateBloodRequest({
      ...validRequest, latitude: '91', longitude: '-181', radiusKm: '101',
    }, '2027-01-01')
    expect(errors).toHaveProperty('latitude')
    expect(errors).toHaveProperty('longitude')
    expect(errors).toHaveProperty('radiusKm')
  })
})

describe('donor and profile validation', () => {
  it('enforces donor age, blood group, consent and donation date rules', () => {
    const errors = validateDonor({
      bloodGroup: 'invalid', age: 17, gender: '', lastDonationDate: '2027-01-02',
      phone: '', city: '', locality: '', contactConsent: false, latitude: 'abc', longitude: '',
    }, '2027-01-01')
    expect(errors).toHaveProperty('bloodGroup')
    expect(errors).toHaveProperty('age')
    expect(errors).toHaveProperty('gender')
    expect(errors).toHaveProperty('lastDonationDate')
    expect(errors).toHaveProperty('contactConsent')
    expect(errors).toHaveProperty('latitude')
  })

  it('allows an existing donor to revoke contact consent', () => {
    const donor = {
      bloodGroup: 'O+', age: 30, gender: 'female', lastDonationDate: '',
      phone: '', city: '', locality: '', contactConsent: false,
    }
    expect(validateDonor(donor, '2026-12-18')).toHaveProperty('contactConsent')
    expect(validateDonor(donor, '2026-12-18', { requireContactConsent: false }))
      .not.toHaveProperty('contactConsent')
  })

  it('allows optional profile details but validates supplied phone and lengths', () => {
    expect(validateProfile({ fullName: '', phone: '', city: '', locality: '' })).toEqual({})
    expect(validateProfile({ fullName: 'x'.repeat(121), phone: 'nope', city: '', locality: '' })).toHaveProperty('fullName')
    expect(validateProfile({ fullName: '', phone: 'nope', city: '', locality: '' })).toHaveProperty('phone')
  })
})

describe('account and matching validation', () => {
  it('requires valid credentials and matching passwords', () => {
    expect(validateCredentials({ email: 'person@example.com', password: 'strongpass', confirmPassword: 'strongpass' })).toEqual({})
    expect(validateCredentials({ email: 'bad', password: 'short', confirmPassword: 'different' })).toMatchObject({
      email: expect.any(String), password: expect.any(String), confirmPassword: expect.any(String),
    })
  })

  it('requires a valid blood group and city for matching', () => {
    expect(validateMatchSearch({ bloodGroup: 'A+', city: 'Springfield', locality: '' })).toEqual({})
    expect(validateMatchSearch({ bloodGroup: '', city: '', locality: '' })).toHaveProperty('city')
  })
})
