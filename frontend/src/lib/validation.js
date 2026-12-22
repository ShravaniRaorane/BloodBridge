import { getLocalDateString } from './date'

const BLOOD_GROUPS = ['O+', 'O-', 'A+', 'A-', 'B+', 'B-', 'AB+', 'AB-']
const PHONE = /^[0-9+ -]{7,15}$/
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function required(value) {
  return typeof value === 'string' && value.trim().length > 0
}

function maxLength(value, max) {
  return value == null || String(value).length <= max
}

function validDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) return false
  const [year, month, day] = value.split('-').map(Number)
  const date = new Date(year, month - 1, day)
  return date.getFullYear() === year
    && date.getMonth() === month - 1
    && date.getDate() === day
}

function validateCoordinates(form, errors) {
  for (const [key, label, min, max] of [
    ['latitude', 'Latitude', -90, 90],
    ['longitude', 'Longitude', -180, 180],
  ]) {
    const value = form[key]
    if (value === undefined || value === null || value === '') continue
    const numeric = Number(value)
    if (!Number.isFinite(numeric) || numeric < min || numeric > max) {
      errors[key] = `${label} must be between ${min} and ${max}.`
    }
  }
}

export function validateBloodRequest(form, today = getLocalDateString()) {
  const errors = {}
  const checkText = (key, label, max) => {
    if (!required(form[key])) errors[key] = `${label} is required.`
    else if (!maxLength(form[key], max)) errors[key] = `${label} must be ${max} characters or fewer.`
  }
  checkText('patientName', 'Patient name', 120)
  if (!BLOOD_GROUPS.includes(form.bloodGroup)) errors.bloodGroup = 'Choose a valid blood group.'
  if (!Number.isInteger(Number(form.unitsRequired)) || Number(form.unitsRequired) < 1 || Number(form.unitsRequired) > 20) {
    errors.unitsRequired = 'Units required must be a whole number from 1 to 20.'
  }
  checkText('hospitalName', 'Hospital name', 150)
  checkText('hospitalAddress', 'Hospital address', 250)
  checkText('city', 'City', 100)
  if (!maxLength(form.locality, 100)) errors.locality = 'Locality must be 100 characters or fewer.'
  checkText('contactPerson', 'Contact person', 120)
  if (!PHONE.test(form.contactNumber || '')) errors.contactNumber = 'Enter a phone number of 7–15 characters using digits, spaces, + or -.'
  if (!['critical', 'urgent', 'normal'].includes(String(form.urgency).toLowerCase())) errors.urgency = 'Choose an urgency level.'
  if (!validDate(form.requiredDate) || form.requiredDate < today) errors.requiredDate = 'Choose today or a future date.'
  if (!maxLength(form.additionalDetails, 1000)) errors.additionalDetails = 'Details must be 1000 characters or fewer.'
  validateCoordinates(form, errors)
  const radiusKm = Number(form.radiusKm ?? 10)
  if (!Number.isInteger(radiusKm) || radiusKm < 1 || radiusKm > 100) {
    errors.radiusKm = 'Matching radius must be a whole number from 1 to 100 km.'
  }
  if (!form.consentGiven) errors.consentGiven = 'Consent is required to submit this request.'
  return errors
}

export function validateDonor(form, today = getLocalDateString(),
  { requireContactConsent = true } = {}) {
  const errors = {}
  if (!BLOOD_GROUPS.includes(form.bloodGroup)) errors.bloodGroup = 'Choose a valid blood group.'
  if (!Number.isInteger(Number(form.age)) || Number(form.age) < 18 || Number(form.age) > 65) errors.age = 'Age must be a whole number from 18 to 65.'
  if (!required(form.gender)) errors.gender = 'Gender is required.'
  else if (!maxLength(form.gender, 30)) errors.gender = 'Gender must be 30 characters or fewer.'
  if (form.lastDonationDate && (!validDate(form.lastDonationDate) || form.lastDonationDate > today)) {
    errors.lastDonationDate = 'Last donation date cannot be in the future.'
  }
  if (form.phone && !PHONE.test(form.phone)) errors.phone = 'Enter a phone number of 7–15 characters using digits, spaces, + or -.'
  if (!maxLength(form.city, 100)) errors.city = 'City must be 100 characters or fewer.'
  if (!maxLength(form.locality, 100)) errors.locality = 'Locality must be 100 characters or fewer.'
  validateCoordinates(form, errors)
  if (requireContactConsent && !form.contactConsent) errors.contactConsent = 'Contact consent is required to register as a donor.'
  return errors
}

export function validateProfile(form) {
  const errors = {}
  if (!maxLength(form.fullName, 120)) errors.fullName = 'Name must be 120 characters or fewer.'
  if (form.phone && !PHONE.test(form.phone)) errors.phone = 'Enter a phone number of 7–15 characters using digits, spaces, + or -.'
  if (!maxLength(form.city, 100)) errors.city = 'City must be 100 characters or fewer.'
  if (!maxLength(form.locality, 100)) errors.locality = 'Locality must be 100 characters or fewer.'
  return errors
}

export function validateCredentials(form) {
  const errors = {}
  if (!EMAIL.test(form.email || '')) errors.email = 'Enter a valid email address.'
  if (!required(form.password)) errors.password = 'Password is required.'
  else if (form.password.length < 6) errors.password = 'Password must be at least 6 characters.'
  if (form.confirmPassword !== undefined && form.password !== form.confirmPassword) errors.confirmPassword = 'Passwords do not match.'
  if (form.fullName !== undefined && !required(form.fullName)) errors.fullName = 'Full name is required.'
  if (form.fullName !== undefined && !maxLength(form.fullName, 120)) errors.fullName = 'Name must be 120 characters or fewer.'
  if (form.phone && !PHONE.test(form.phone)) errors.phone = 'Enter a phone number of 7–15 characters using digits, spaces, + or -.'
  if (!maxLength(form.city, 100)) errors.city = 'City must be 100 characters or fewer.'
  if (!maxLength(form.locality, 100)) errors.locality = 'Locality must be 100 characters or fewer.'
  return errors
}

export function validateMatchSearch(form) {
  const errors = {}
  if (!BLOOD_GROUPS.includes(form.bloodGroup)) errors.bloodGroup = 'Choose a valid blood group.'
  if (!required(form.city)) errors.city = 'City is required.'
  if (!maxLength(form.locality, 100)) errors.locality = 'Locality must be 100 characters or fewer.'
  return errors
}
