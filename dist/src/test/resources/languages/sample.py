import os


@decorator
class Greeter(Base):
    """Greets."""

    async def greet(self, *names: str, loud=False) -> None:
        for name in [n for n in names if n]:
            print(f"hello {name}" if not loud else name.upper())


match os.name:
    case "posix":
        x = {**{}, 'a': lambda y: y ** 2}
