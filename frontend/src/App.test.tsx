import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import App from './App';

describe('Shreshth ERP App', () => {
  it('renders login page when unauthenticated', () => {
    render(<App />);
    expect(screen.getByRole('heading', { name: /Shreshth Flour Mill ERP/i })).toBeTruthy();
    expect(screen.getByLabelText(/Tenant \/ Mill Code/i)).toBeTruthy();
    expect(screen.getByRole('button', { name: /Sign in/i })).toBeTruthy();
  });
});
