import request from '@/utils/request'

export function getDistrictTree(params) {
  return request({
    url: '/map/district/tree',
    method: 'get',
    params
  })
}

export function getMapTips(params) {
  return request({
    url: '/map/tips',
    method: 'get',
    params
  })
}

export function getMapRegeo(params) {
  return request({
    url: '/map/regeo',
    method: 'get',
    params
  })
}
