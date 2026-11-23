"""Server-authoritative two-player Four in a Row tables."""
from dataclasses import dataclass, field
from threading import Lock
from time import monotonic
from uuid import uuid4

WIDTH, HEIGHT = 7, 6


@dataclass
class Match:
    players: tuple[str, str]
    id: str = field(default_factory=lambda: uuid4().hex)
    board: list[int] = field(default_factory=lambda: [0] * (WIDTH * HEIGHT))
    turn: int = 1
    winner: int = 0
    state: str = 'invited'
    updated: float = field(default_factory=monotonic)

    def drop(self, seat, column):
        if self.state != 'playing' or self.turn != seat:
            raise ValueError('Сейчас ход соперника')
        if type(column) is not int or not 0 <= column < WIDTH:
            raise ValueError('Выберите столбец')
        for row in range(HEIGHT - 1, -1, -1):
            if not self.board[row * WIDTH + column]:
                break
        else:
            raise ValueError('Столбец заполнен')
        self.board[row * WIDTH + column] = seat
        if any(self.line(row, column, dy, dx, seat) + self.line(row, column, -dy, -dx, seat) >= 3
               for dy, dx in ((0, 1), (1, 0), (1, 1), (1, -1))):
            self.state, self.winner = 'finished', seat
        elif all(self.board):
            self.state = 'finished'
        else:
            self.turn = 3 - seat

    def line(self, row, column, dy, dx, seat):
        count = 0
        row, column = row + dy, column + dx
        while 0 <= row < HEIGHT and 0 <= column < WIDTH and self.board[row * WIDTH + column] == seat:
            count += 1
            row, column = row + dy, column + dx
        return count

    def view(self, actor):
        seat = self.players.index(actor) + 1
        return dict(id=self.id, peer=self.players[2-seat], board=self.board.copy(),
                    seat=seat, turn=self.turn, winner=self.winner, state=self.state)


class FourGames:
    def __init__(self):
        self.lock = Lock()
        self.matches = {}

    def handle(self, room, actor, request, is_contact):
        action = request.get('action') if request.get('op') == 'four' else None
        with self.lock:
            now = monotonic()
            for key, match in list(self.matches.items()):
                if now - match.updated > (900 if match.state == 'invited' else 7200):
                    del self.matches[key]
            key = (room, actor)
            match = self.matches.get(key)
            result = {}
            try:
                if action == 'invite':
                    target = request.get('target')
                    if not is_contact or target == actor:
                        raise ValueError('Выберите контакт из MAX')
                    other = self.matches.get((room, target))
                    if any(m and m.state != 'finished' for m in (match, other)):
                        raise ValueError('Один из игроков уже участвует в партии')
                    if len(self.matches) >= 2048:
                        raise ValueError('Все игровые столы заняты')
                    match = Match((actor, target))
                    self.matches[key] = self.matches[(room, target)] = match
                elif action in ('accept', 'decline', 'cancel', 'drop', 'resign', 'close'):
                    if not match or request.get('id') != match.id:
                        raise ValueError('Партия уже изменилась')
                    seat = match.players.index(actor) + 1
                    if action == 'accept' and match.state == 'invited' and seat == 2:
                        match.state = 'playing'
                    elif match.state == 'invited' and ((action == 'decline' and seat == 2) or (action == 'cancel' and seat == 1)):
                        match.state = 'finished'
                        match.winner = 0
                    elif action == 'drop':
                        match.drop(seat, request.get('column'))
                    elif action == 'resign' and match.state == 'playing':
                        match.state, match.winner = 'finished', 3 - seat
                    elif action == 'close' and match.state == 'finished':
                        del self.matches[key]
                        match = None
                    else:
                        raise ValueError('Действие недоступно')
                    if match:
                        match.updated = now
                elif action:
                    raise ValueError('Неизвестное действие')
            except ValueError as error:
                result['error'] = str(error)
            if match:
                result['match'] = match.view(actor)
            return result
