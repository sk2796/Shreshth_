import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useNavigate } from 'react-router-dom';
import { Wheat } from 'lucide-react';
import { useAuth } from '../lib/auth';
import { ApiError } from '../lib/api';
import { FormField, TextInput } from '../components/FormControls';

const loginSchema = z.object({
  tenantCode: z.string().min(1, 'Tenant code is required').max(40),
  username: z.string().min(1, 'Username is required').max(80),
  password: z.string().min(4, 'Password is required').max(128),
});

type LoginForm = z.infer<typeof loginSchema>;

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<LoginForm>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      tenantCode: 'SHRESHTH',
      username: 'admin',
      password: '',
    },
  });

  const onSubmit = async (values: LoginForm) => {
    setServerError(null);
    try {
      await login(values.tenantCode, values.username, values.password);
      navigate('/', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setServerError(err.message);
      } else {
        setServerError('Unable to reach server.');
      }
    }
  };

  return (
    <main className="flex min-h-screen items-center justify-center bg-[var(--bg)] px-4 py-10">
      <div className="w-full max-w-md rounded-xl border border-[var(--border)] bg-[var(--surface)] p-6 shadow-sm">
        <div className="mb-6 flex items-center gap-3">
          <span className="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-[var(--accent)] text-[var(--accent-fg)]">
            <Wheat className="h-5 w-5" aria-hidden="true" />
          </span>
          <div>
            <h1 className="text-lg font-semibold text-[var(--text)]">Shreshth Flour Mill ERP</h1>
            <p className="text-xs text-[var(--text-muted)]">Multi-tenant SaaS &amp; Desktop Operations</p>
          </div>
        </div>

        {serverError && (
          <div role="alert" className="mb-4 rounded-md border border-[var(--danger)]/40 bg-[var(--danger)]/10 px-3 py-2 text-xs text-[var(--danger)]">
            {serverError}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
          <FormField label="Tenant / Mill Code" required error={errors.tenantCode?.message}>
            {(id, describedBy) => (
              <TextInput
                id={id}
                aria-describedby={describedBy}
                autoComplete="organization"
                {...register('tenantCode')}
              />
            )}
          </FormField>

          <FormField label="Username" required error={errors.username?.message}>
            {(id, describedBy) => (
              <TextInput
                id={id}
                aria-describedby={describedBy}
                autoComplete="username"
                {...register('username')}
              />
            )}
          </FormField>

          <FormField label="Password" required error={errors.password?.message}>
            {(id, describedBy) => (
              <TextInput
                id={id}
                type="password"
                aria-describedby={describedBy}
                autoComplete="current-password"
                {...register('password')}
              />
            )}
          </FormField>

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full rounded-md bg-[var(--accent)] px-4 py-2.5 text-sm font-medium text-[var(--accent-fg)] disabled:opacity-60"
          >
            {isSubmitting ? 'Signing in...' : 'Sign in'}
          </button>
        </form>

        <div className="mt-5 rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-3 text-xs text-[var(--text-muted)]">
          <div className="mb-1.5 font-medium text-[var(--text)]">Dev Demo Seed Credentials</div>
          <p>Tenant: <code>SHRESHTH</code> | Password: <code>Password@123</code></p>
          <div className="mt-2 flex flex-wrap gap-1.5">
            {(['admin', 'purchase', 'storekeeper', 'production', 'packaging', 'sales', 'dispatch', 'accounts', 'viewer'] as const).map((u) => (
              <button
                key={u}
                type="button"
                onClick={() => {
                  setValue('tenantCode', 'SHRESHTH');
                  setValue('username', u);
                  setValue('password', 'Password@123');
                }}
                className="rounded border border-[var(--border)] bg-[var(--surface)] px-2 py-0.5 text-[11px] font-medium text-[var(--text)] hover:border-[var(--accent)]"
              >
                {u}
              </button>
            ))}
          </div>
        </div>
      </div>
    </main>
  );
}
