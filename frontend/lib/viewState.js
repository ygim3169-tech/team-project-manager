// 접속한 동안 유지할 화면 상태(필터, 그룹 접힘) (architecture T10: sessionStorage, 팀·화면별).
// 서버에서 그릴 때는 sessionStorage가 없으므로, 화면이 브라우저에 뜬 뒤(useEffect 안에서)만 읽습니다.

function storageKey(teamId, screen) {
  return "teamplan:team" + teamId + ":" + screen;
}

export function readViewState(teamId, screen) {
  try {
    const text = window.sessionStorage.getItem(storageKey(teamId, screen));
    if (text) {
      return JSON.parse(text);
    }
  } catch (error) {
    // 저장소를 쓸 수 없으면 기본값으로 시작합니다.
  }
  return null;
}

export function writeViewState(teamId, screen, value) {
  try {
    window.sessionStorage.setItem(storageKey(teamId, screen), JSON.stringify(value));
  } catch (error) {
    // 저장하지 못해도 화면 동작에는 영향이 없습니다.
  }
}
