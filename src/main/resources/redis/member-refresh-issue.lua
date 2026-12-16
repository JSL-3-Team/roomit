if redis.call('EXISTS', KEYS[1]) == 1 then
    return 0
end

redis.call('HSET', KEYS[1], 'memberId', ARGV[1], 'current', ARGV[2], 'usedExpiryApplied', '1')
redis.call('EXPIRE', KEYS[1], ARGV[3])
return 1
