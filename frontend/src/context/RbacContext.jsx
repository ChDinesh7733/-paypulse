import React, { createContext, useContext, useState } from 'react';

export const INSTITUTIONAL_ROLES = {
  TREASURY_OFFICER: {
    id: 'TREASURY_OFFICER',
    name: 'Treasury Officer (Maker)',
    badge: 'Maker Desk',
    color: 'indigo',
    avatar: 'AM',
    user: 'alex.morgan@paypulse.corp',
    title: 'Senior Treasury Liquidity Manager',
    permissions: [
      'TREASURY_TRANSFER_INITIATE',
      'SPOT_FX_EXECUTE',
      'NOSTRO_REBALANCE',
      'BULK_PAYOUT_INITIATE'
    ],
    restrictions: [
      'BLOCKED: Self-approval on transactions > ₹5,00,000 (Mandates 4-Eyes Dual-Control)',
      'BLOCKED: System configuration & policy mutation'
    ]
  },
  SETTLEMENT_CHECKER: {
    id: 'SETTLEMENT_CHECKER',
    name: 'Settlement Checker (4-Eyes Approval)',
    badge: 'Checker Desk',
    color: 'emerald',
    avatar: 'ER',
    user: 'elena.rostova@paypulse.corp',
    title: 'VP of Settlement Operations & Dual-Control',
    permissions: [
      'DUAL_CONTROL_4EYES_APPROVE',
      'FIDO2_HARDWARE_RELEASE',
      'DISPUTE_ADJUDICATION',
      'LEDGER_REVERSAL_EXECUTE'
    ],
    restrictions: [
      'BLOCKED: Initial payment origination (Separation of duties)',
      'BLOCKED: Modifying risk rule thresholds'
    ]
  },
  COMPLIANCE_AUDITOR: {
    id: 'COMPLIANCE_AUDITOR',
    name: 'Regulatory & Compliance Auditor',
    badge: 'Auditor WORM',
    color: 'amber',
    avatar: 'MV',
    user: 'marcus.vance@rbi-audit.gov',
    title: 'Senior Bank Supervisor & PMLA Inspector',
    permissions: [
      'LEDGER_READ_WORM_EXPORT',
      'AML_SANCTION_INSPECT',
      'BSA_EFILING_GENERATE',
      'ZERO_KNOWLEDGE_PROOF_VERIFY'
    ],
    restrictions: [
      'STRICT READ-ONLY: Forbidden from initiating or modifying transfers',
      'BLOCKED: Changing node configuration or bypass rules'
    ]
  },
  DEVOPS_SRE: {
    id: 'DEVOPS_SRE',
    name: 'DevOps & Chaos Reliability Engineer',
    badge: 'SRE / Chaos',
    color: 'rose',
    avatar: 'DK',
    user: 'dave.k@paypulse.infra',
    title: 'Staff Site Reliability Engineer (SRE)',
    permissions: [
      'CHAOS_FAULT_INJECT',
      'CIRCUIT_BREAKER_OVERRIDE',
      'POLICY_WASM_HOT_RELOAD',
      'KAFKA_PARTITION_RESET',
      'TOPOLOGY_FAILOVER_TRIGGER'
    ],
    restrictions: [
      'BLOCKED: Access to customer PII or raw financial balances',
      'BLOCKED: Movement of corporate capital'
    ]
  },
  CHIEF_RISK_OFFICER: {
    id: 'CHIEF_RISK_OFFICER',
    name: 'Chief Risk Officer (Super Admin)',
    badge: 'CRO SuperAdmin',
    color: 'purple',
    avatar: 'SC',
    user: 'sarah.chen@paypulse.corp',
    title: 'Managing Director & Global Head of Risk',
    permissions: [
      'ALL_PERMISSIONS_OVERRIDE',
      'VAR_LIMIT_MUTATE',
      'GLOBAL_SANDBOX_ADAPT',
      'EMERGENCY_CIRCUIT_HALT'
    ],
    restrictions: [
      'All overrides logged directly to immutable Kafka WORM audit topic'
    ]
  }
};

const RbacContext = createContext();

export function RbacProvider({ children }) {
  const [activeRoleKey, setActiveRoleKey] = useState('TREASURY_OFFICER');
  const [isRbacModalOpen, setIsRbacModalOpen] = useState(false);
  const [authAlert, setAuthAlert] = useState(null);

  const activeRole = INSTITUTIONAL_ROLES[activeRoleKey] || INSTITUTIONAL_ROLES.TREASURY_OFFICER;

  // Generate synthetic RFC 7519 HMAC-SHA256 JWT representation
  const generateJwt = (role) => {
    const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
    const payload = btoa(JSON.stringify({
      sub: role.user,
      role: role.id,
      scope: role.permissions,
      iss: "paypulse-security-mesh",
      iat: Math.floor(Date.now() / 1000),
      exp: Math.floor(Date.now() / 1000) + 3600
    }));
    const sig = "sig_" + Math.random().toString(36).substring(2, 18);
    return `${header}.${payload}.${sig}`;
  };

  const [jwtToken, setJwtToken] = useState(() => generateJwt(activeRole));

  const switchRole = (roleKey) => {
    if (INSTITUTIONAL_ROLES[roleKey]) {
      setActiveRoleKey(roleKey);
      setJwtToken(generateJwt(INSTITUTIONAL_ROLES[roleKey]));
      setAuthAlert({
        type: 'success',
        message: `Authenticated as ${INSTITUTIONAL_ROLES[roleKey].name}. Session JWT refreshed.`
      });
      setTimeout(() => setAuthAlert(null), 3500);
    }
  };

  const hasPermission = (permissionKey) => {
    if (activeRole.id === 'CHIEF_RISK_OFFICER') return true;
    return activeRole.permissions.includes(permissionKey);
  };

  const assertPermission = (permissionKey, actionDescription) => {
    if (hasPermission(permissionKey)) {
      return true;
    }
    setAuthAlert({
      type: 'error',
      message: `403 FORBIDDEN: Role "${activeRole.name}" lacks permission "${permissionKey}" required for "${actionDescription}".`
    });
    setTimeout(() => setAuthAlert(null), 4500);
    return false;
  };

  return (
    <RbacContext.Provider value={{
      activeRole,
      activeRoleKey,
      switchRole,
      hasPermission,
      assertPermission,
      jwtToken,
      isRbacModalOpen,
      setIsRbacModalOpen,
      authAlert,
      roles: INSTITUTIONAL_ROLES
    }}>
      {children}
    </RbacContext.Provider>
  );
}

export function useRbac() {
  return useContext(RbacContext);
}
