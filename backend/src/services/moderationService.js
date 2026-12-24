const ALLOWED_REPORT_REASONS = new Set([
  'misleading_info',
  'fake_or_suspicious',
  'inappropriate_content',
  'incorrect_pricing',
  'duplicate_listing',
  'provider_misconduct',
  'other',
]);

const PUBLIC_SERVICE_MODERATION_SQL = "COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')";

function getDefaultThresholds() {
  const flag = Number(process.env.MODERATION_FLAG_THRESHOLD);
  const suspend = Number(process.env.MODERATION_AUTO_SUSPEND_THRESHOLD);
  return {
    flag_threshold: Number.isInteger(flag) && flag >= 1 ? flag : 3,
    auto_suspend_threshold: Number.isInteger(suspend) && suspend >= 2 ? suspend : 5,
  };
}

async function getModerationThresholds(client) {
  const defaults = getDefaultThresholds();
  try {
    const { rows } = await client.query(
      `SELECT key, int_value
       FROM moderation_settings
       WHERE key IN ('flag_threshold', 'auto_suspend_threshold')`
    );
    const result = { ...defaults };
    for (const row of rows) {
      if (row.key === 'flag_threshold' && Number(row.int_value) >= 1) {
        result.flag_threshold = Number(row.int_value);
      }
      if (row.key === 'auto_suspend_threshold' && Number(row.int_value) >= 2) {
        result.auto_suspend_threshold = Number(row.int_value);
      }
    }
    if (result.auto_suspend_threshold <= result.flag_threshold) {
      result.auto_suspend_threshold = result.flag_threshold + 1;
    }
    return result;
  } catch (err) {
    return defaults;
  }
}

async function countActiveServiceReports(client, serviceId) {
  const { rows } = await client.query(
    `SELECT COUNT(DISTINCT customer_id)::int AS active_report_count
     FROM service_reports
     WHERE service_id = $1 AND status IN ('pending', 'validated')`,
    [serviceId]
  );
  return Number(rows[0]?.active_report_count || 0);
}

/**
 * Evaluates unique active report count against configurable thresholds and updates
 * services.moderation_status + service_moderation_events inside the active transaction.
 */
async function evaluateServiceModeration(client, serviceId, currentStatus) {
  const thresholds = await getModerationThresholds(client);
  const reportCount = await countActiveServiceReports(client, serviceId);

  if (currentStatus === 'permanently_deactivated') {
    return { nextStatus: currentStatus, transition: null, reportCount, thresholds };
  }

  if (reportCount >= thresholds.auto_suspend_threshold && currentStatus !== 'temporarily_suspended') {
    const reason = `Automatically temporarily suspended after reaching ${reportCount} unique customer reports (threshold: ${thresholds.auto_suspend_threshold}).`;
    await client.query(
      `UPDATE services
       SET moderation_status = 'temporarily_suspended',
           moderation_reason = $1,
           moderated_at = NOW(),
           updated_at = NOW()
       WHERE id = $2`,
      [reason, serviceId]
    );
    await client.query(
      `INSERT INTO service_moderation_events (service_id, action, actor_type, reason, report_count_snapshot)
       VALUES ($1, 'temporarily_suspended', 'system', $2, $3)`,
      [serviceId, reason, reportCount]
    );
    return {
      nextStatus: 'temporarily_suspended',
      transition: 'temporarily_suspended',
      reason,
      reportCount,
      thresholds,
    };
  }

  if (reportCount >= thresholds.flag_threshold && currentStatus === 'approved') {
    const reason = `Flagged for admin review after ${reportCount} unique customer reports (threshold: ${thresholds.flag_threshold}).`;
    await client.query(
      `UPDATE services
       SET moderation_status = 'flagged',
           moderation_reason = $1,
           moderated_at = NOW(),
           updated_at = NOW()
       WHERE id = $2`,
      [reason, serviceId]
    );
    await client.query(
      `INSERT INTO service_moderation_events (service_id, action, actor_type, reason, report_count_snapshot)
       VALUES ($1, 'flagged', 'system', $2, $3)`,
      [serviceId, reason, reportCount]
    );
    return {
      nextStatus: 'flagged',
      transition: 'flagged',
      reason,
      reportCount,
      thresholds,
    };
  }

  return { nextStatus: currentStatus, transition: null, reportCount, thresholds };
}

module.exports = {
  ALLOWED_REPORT_REASONS,
  PUBLIC_SERVICE_MODERATION_SQL,
  getDefaultThresholds,
  getModerationThresholds,
  countActiveServiceReports,
  evaluateServiceModeration,
};
